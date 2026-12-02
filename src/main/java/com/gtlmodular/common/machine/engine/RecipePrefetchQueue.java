package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;

final class RecipePrefetchQueue {

    /** 队列最大积压：超了就不再展开，防止配方表几千条把内存吃满。 */
    private static final int MAX_QUEUE = 256;

    private static final long IDLE_PARK_NANOS = 50_000L;

    private final ConcurrentLinkedQueue<GTRecipe> queue = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean enabled = new AtomicBoolean(true);
    private final AtomicLong prefetched = new AtomicLong();
    private final AtomicLong consumed = new AtomicLong();

    private volatile List<GTRecipeType> scanTypes = List.of();

    private int rotate = 0;

    private volatile java.lang.Thread worker;

    void tick(boolean needPrefetch) {
        if (needPrefetch && enabled.get() && running.compareAndSet(false, true)) {
            startWorker();
        } else if (!needPrefetch && running.getAndSet(false)) {
            stopWorker();
        }
    }

    private void startWorker() {
        try {
            Class<?> threadClass = java.lang.Thread.class;
            Method ofVirtual = threadClass.getMethod("ofVirtual");
            Object builder = ofVirtual.invoke(null);
            Method name = builder.getClass().getMethod("name", String.class);
            name.invoke(builder, "gtlmodular-recipe-prefetch");
            Method unstarted = builder.getClass().getMethod("unstarted", Runnable.class);
            java.lang.Thread t = (java.lang.Thread) unstarted.invoke(builder, (Runnable) this::runLoop);
            this.worker = t;
            t.start();
        } catch (RuntimeException | ReflectiveOperationException | LinkageError e) {
            running.set(false);
            this.worker = null;
        }
    }

    private void stopWorker() {
        java.lang.Thread t = this.worker;
        this.worker = null;
        if (t != null) {
            LockSupport.unpark(t);
        }
    }

    private void runLoop() {
        try {
            while (running.get()) {
                List<GTRecipeType> types = this.scanTypes;
                boolean didWork = false;
                if (!types.isEmpty() && queue.size() < MAX_QUEUE) {
                    for (int i = 0; i < types.size(); i++) {
                        GTRecipeType type = types.get(i);
                        if (type == null) {
                            continue;
                        }
                        List<GTRecipe> recipes = BatchFinder.recipesFor(type);
                        if (recipes == null || recipes.isEmpty()) {
                            continue;
                        }
                        int n = recipes.size();
                        // 从轮换游标开始扫，避免每轮都从头把同一批配方塞满队列。
                        int start = rotate % n;
                        for (int k = 0; k < n && running.get() && queue.size() < MAX_QUEUE; k++) {
                            GTRecipe recipe = recipes.get((start + k) % n);
                            if (recipe == null || recipe.isFuel()) {
                                continue;
                            }
                            if (queue.offer(recipe)) {
                                prefetched.incrementAndGet();
                                didWork = true;
                            }
                        }
                        rotate = (start + n) % n;
                    }
                }
                if (!didWork) {
                    LockSupport.parkNanos(IDLE_PARK_NANOS);
                }
            }
        } catch (Throwable t) {

        } finally {
            running.set(false);
        }
    }

    void setScanTypes(GTRecipeType[] types) {
        int n = types == null ? 0 : types.length;
        List<GTRecipeType> cur = this.scanTypes;
        if (n == 0) {
            if (!cur.isEmpty()) {
                this.scanTypes = List.of();
            }
            return;
        }
        if (cur.size() == n) {
            boolean same = true;
            for (int i = 0; i < n; i++) {
                if (cur.get(i) != types[i]) {
                    same = false;
                    break;
                }
            }
            if (same) {
                return;
            }
        }
        this.scanTypes = List.of(types);
    }

    /** 主线程取一条预取候选；空了返回 null，由调用方回退原扫描。 */
    GTRecipe poll() {
        GTRecipe recipe = queue.poll();
        if (recipe != null) {
            consumed.incrementAndGet();
        }
        return recipe;
    }

    int queued() {
        return queue.size();
    }

    long prefetched() {
        return prefetched.get();
    }

    long consumed() {
        return consumed.get();
    }

    void reset() {
        enabled.set(false);
        running.set(false);
        java.lang.Thread t = this.worker;
        this.worker = null;
        if (t != null) {
            LockSupport.unpark(t);
        }
        queue.clear();
        prefetched.set(0);
        consumed.set(0);
        scanTypes = List.of();
    }

    void enable() {
        enabled.set(true);
    }
}
