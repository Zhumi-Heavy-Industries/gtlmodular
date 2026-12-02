package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeSerializer;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public final class ConcurrentRecipeEngine {

    public interface Host {

        IRecipeLogicMachine machine();

        int slots();

        Thread openThread();

        boolean tickInputs(Thread thread);

        void finishOutputs(Thread thread);
    }

    public static final String TAG_BATCHES = "gtlmodular_print_threads";

    private static final String TAG_PROGRESS = "progress";
    private static final String TAG_ID = "id";
    private static final String TAG_RECIPE = "recipe";

    private final List<Thread> threads = new ArrayList<>();

    private final List<Thread> finishedScratch = new ArrayList<>();

    private long openCooldownUntil = Long.MIN_VALUE;

    /** 断档冷却 tick 数（短，避免断档后新料晚一个窗口才被看到）。 */
    private static final int OPEN_COOLDOWN_TICKS = 5;

    public int size() {
        return threads.size();
    }

    public Thread get(int index) {
        return threads.get(index);
    }

    public boolean isEmpty() {
        return threads.isEmpty();
    }

    public void clear() {
        threads.clear();
    }

    public void resetRecipeLogic() {
        threads.clear();
    }

    public void tick(Host host) {
        if (host == null) {
            return;
        }

        finishedScratch.clear();
        int write = 0;
        for (int i = 0; i < threads.size(); i++) {
            Thread thread = threads.get(i);
            if (host.tickInputs(thread)) {
                thread.progress++;
            }
            if (thread.finished()) {
                finishedScratch.add(thread);
            } else {
                threads.set(write++, thread);
            }
        }
        while (threads.size() > write) {
            threads.remove(threads.size() - 1);
        }
        for (int i = 0; i < finishedScratch.size(); i++) {
            host.finishOutputs(finishedScratch.get(i));
        }

        int slots = Math.max(1, host.slots());
        long now = 0L;
        try {
            var self = host.machine() == null ? null : host.machine().self();
            now = self == null ? 0L : self.getOffsetTimer();
        } catch (Throwable ignored) {
            now = Long.MAX_VALUE;
        }
        if (threads.size() < slots && now >= openCooldownUntil) {
            boolean openedAny = false;
            while (threads.size() < slots) {
                Thread thread = host.openThread();
                if (thread == null) {
                    break;
                }
                threads.add(thread);
                openedAny = true;
            }
            if (!openedAny && threads.size() < slots && now != Long.MAX_VALUE) {
                openCooldownUntil = now + OPEN_COOLDOWN_TICKS;
            }
        }
    }

    public void pokeOpen() {
        openCooldownUntil = Long.MIN_VALUE;
    }

    public void save(CompoundTag parent) {
        if (parent == null) {
            return;
        }
        ListTag list = new ListTag();
        for (Thread thread : threads) {
            CompoundTag entry = new CompoundTag();
            entry.putInt(TAG_PROGRESS, thread.progress);
            entry.putString(
                TAG_ID, thread.recipe.getId() == null ? "" : thread.recipe.getId().toString()
            );
            GTRecipeSerializer.CODEC
                .encodeStart(NbtOps.INSTANCE, thread.recipe)
                .result()
                .ifPresent(encoded -> entry.put(TAG_RECIPE, encoded));
            list.add(entry);
        }
        parent.put(TAG_BATCHES, list);
    }

    public void load(CompoundTag parent) {
        threads.clear();
        if (parent == null) {
            return;
        }
        ListTag list = parent.getList(TAG_BATCHES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            try {
                CompoundTag entry = list.getCompound(i);
                Tag encoded = entry.get(TAG_RECIPE);
                if (encoded == null) {

                    continue;
                }
                GTRecipe recipe = GTRecipeSerializer.CODEC
                    .parse(NbtOps.INSTANCE, encoded)
                    .result()
                    .orElse(null);
                if (recipe == null) {

                    continue;
                }
                ResourceLocation id = ResourceLocation.tryParse(entry.getString(TAG_ID));
                if (id == null) {

                    continue;
                }
                recipe.setId(id);
                threads.add(Thread.restore(recipe, entry.getInt(TAG_PROGRESS), Thread.nextId()));
            } catch (RuntimeException e) {

            }
        }
        if (!threads.isEmpty()) {}
    }
}
