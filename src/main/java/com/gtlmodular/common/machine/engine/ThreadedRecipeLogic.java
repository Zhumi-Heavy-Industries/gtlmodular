package com.gtlmodular.common.machine.engine;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.machine.fuel.AccelerateHatchLogic;
import com.gtlmodular.common.machine.fuel.ExtendedOverclockLogic;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.gtlcore.gtlcore.api.machine.multiblock.ParallelMachine;
import org.gtlcore.gtlcore.api.machine.trait.IRecipeCapabilityMachine;
import org.gtlcore.gtlcore.api.machine.trait.MEPart.IMEPatternPartMachine;
import org.gtlcore.gtlcore.api.machine.trait.MEPatternRecipeHandlePart;
import org.gtlcore.gtlcore.api.recipe.RecipeResult;
import org.gtlcore.gtlcore.api.recipe.RecipeRunnerHelper;
import org.gtlcore.gtlcore.common.machine.trait.MultipleRecipesLogic;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ThreadedRecipeLogic extends RecipeLogic
    implements IThreadBatchLogic, IBatchLogicOwner {

    private final ConcurrentRecipeEngine engine = new ConcurrentRecipeEngine();

    private final IThreadedRecipeMachine threaded;

    private final CrossRecipeTrait trait;

    private final BatchFinder finder;

    private final RecipePrefetchQueue prefetch = new RecipePrefetchQueue();

    private final BatchDiagnostics diag;

    private final BatchIo io;

    private final BatchWatchdog watchdog;

    private final IdleTableFollow idleTableFollow = new IdleTableFollow();

    private final EnergyBufferHandler energyBuffer;

    private boolean scanForced;

    private UUID gridUser;

    private static final String TAG_GRID_USER = "gtlmodular_grid_user";

    public void setGridUser(UUID user) {
        if (user != null) {
            this.gridUser = user;
            try {
                machine.self().markDirty();
            } catch (Throwable ignored) {}
        }
    }

    public UUID getGridUser() {
        return this.gridUser;
    }

    private RecipeLogic original;

    private boolean engineMode = true;

    private boolean originalWorkingSynced;

    private boolean originalCreateFailed;

    public ThreadedRecipeLogic(IRecipeLogicMachine machine) {
        super(machine);
        this.threaded = (IThreadedRecipeMachine) machine;
        this.diag = new BatchDiagnostics(machine);
        this.trait = new CrossRecipeTrait(machine, threaded, engine);
        this.finder = new BatchFinder(machine, this, engine, diag, trait);
        this.trait.attachFinder(finder);
        this.io = new BatchIo(machine, this, finder, diag);
        this.watchdog = new BatchWatchdog();
        this.energyBuffer = GTLModularConfig.isThreadingEnergyBuffer() ? new EnergyBufferHandler(
            machine,
            GTLModularConfig.getThreadingEnergyBufferTicks(),
            this::getGridUser
        ) : null;
        ThreadWakeSweeper.register(this);
    }

    private void updateEngineGate() {
        if (!threaded.engineRequiresThreadHatch()) {
            return;
        }
        boolean hatch = trait.getThread() > 0;
        if (hatch) {
            if (!engineMode) {
                engineMode = true;
                if (original != null) {
                    original.resetRecipeLogic();
                }
            }
            return;
        }
        if (original == null && !originalCreateFailed) {
            try {
                original = threaded.createEngineFallbackLogic();
                if (original == null && machine instanceof ParallelMachine parallelMachine) {
                    original = new OriginalRecipesLogic(parallelMachine);
                }
                if (original == null) {
                    // 机器既没自带原逻辑、也不是 ParallelMachine ⇒ 没有可回退的东西：
                    originalCreateFailed = true;
                }
            } catch (Throwable t) {
                original = null;
                originalCreateFailed = true;
                GTLModular.LOGGER.warn(
                    "[gtlmodular] {} 的原逻辑无法创建（跨版本 mixin 强转），本机保持引擎模式：{}",
                    machine.self().getPos(),
                    t.toString()
                );
            }
        }
        if (original != null && engineMode) {
            engineMode = false;
            originalWorkingSynced = false;
            if (energyBuffer != null) {
                energyBuffer.flushBack();
            }
            engine.resetRecipeLogic();
            resetPrefetch();
        }
    }

    private boolean originalActive() {
        return original != null && !engineMode;
    }

    private void tickOriginal() {
        if (!originalWorkingSynced) {
            originalWorkingSynced = true;
            try {
                original.setWorkingEnabled(isWorkingEnabled());
            } catch (Throwable t) {}
        }
        original.serverTick();
        this.progress = original.getProgress();
        this.duration = original.getDuration();
        this.lastRecipe = original.getLastRecipe();
        this.totalContinuousRunningTime = original.getTotalContinuousRunningTime();
        Status status = original.getStatus();
        if (status != getStatus()) {
            setStatus(status);
        }
    }

    private static final class OriginalRecipesLogic extends MultipleRecipesLogic {

        OriginalRecipesLogic(ParallelMachine machine) {
            super(machine);
        }

        @Override
        public void updateTickSubscription() {
            // 由通用引擎统一驱动，这里必须是空实现（双推会把进度/扣料翻倍）。
        }
    }

    protected boolean useNativeRecipeLogic() {
        return false;
    }

    @Override
    public void serverTick() {
        if (useNativeRecipeLogic()) {
            super.serverTick();
            return;
        }
        if (isSuspend()) {
            return;
        }
        updateEngineGate();
        if (originalActive()) {
            scanForced = false;
            tickOriginal();
            maybeIdleUnsubscribe();
            return;
        }
        scanForced = false;
        updatePrefetchQueue();
        if (energyBuffer != null) {
            energyBuffer.tick();
        }
        if (engine.size() > 0 && !machine.onWorking()) {
            setWaiting(null);
            return;
        }
        finder.beginTick();
        engine.tick(new HostImpl());

        watchdog.tick(engine, machine);
        diag.logIdle(crossTableScan(), engine.size());
        idleTableFollow.tick(machine, engine.size());
        writeDisplay();
        writeStatus();
        maybeIdleUnsubscribe();
    }

    private void updatePrefetchQueue() {
        boolean independent = trait.isIndependentThread();
        boolean need = independent && engine.size() < Math.max(1, trait.slotCount());
        if (!independent) {
            prefetch.enable();
        }
        if (need) {
            GTRecipeType[] types = crossTableScan() ? machine.getRecipeTypes() :
                new GTRecipeType[] { machine.getRecipeType() };
            prefetch.setScanTypes(types);
        }
        prefetch.tick(need);
    }

    /** 供 {@link BatchFinder} 从共享队列取预取候选（null = 队列空，回退原扫描）。 */
    @Override
    @Nullable
    public GTRecipe prefetchedCandidate() {
        return prefetch.poll();
    }

    public int prefetchQueued() {
        return prefetch.queued();
    }

    public long prefetchCount() {
        return prefetch.prefetched();
    }

    public long prefetchConsumed() {
        return prefetch.consumed();
    }

    public void resetPrefetch() {
        prefetch.reset();
        prefetch.enable();
    }

    private void writeDisplay() {
        if (engine.size() > 0) {
            Thread primary = engine.get(0);
            this.lastRecipe = primary.recipe;
            this.progress = primary.progress;
            this.duration = primary.duration;
            if (!isWorking()) {
                setStatus(Status.WORKING);
            }
        } else {
            this.progress = 0;
            this.duration = 0;
            if (!isIdle()) {
                setStatus(Status.IDLE);
            }
        }
    }

    private void writeStatus() {
        if (!GTLModularConfig.isThreadingStatusDisplay()) {
            return;
        }
        try {
            if (engine.size() > 0) {
                RecipeResult.of(machine, RecipeResult.SUCCESS);
                RecipeResult.ofWorking(machine, RecipeResult.SUCCESS);
                return;
            }
            if (!GTLModularConfig.isThreadingStatusFailureReason()) {
                return;
            }
            String reason = diag.lastRejectReason();
            if (reason == null || reason.isEmpty() || reason.equals("（还没试）") || reason.equals("有配方可跑")) {
                return;
            }
            RecipeResult.of(machine, RecipeResult.fail(Component.literal(reason)));
        } catch (Throwable ignored) {}
    }

    @Override
    public void setProgress(int progress) {
        if (!originalActive() && engine.size() > 0) {
            int delta = progress - this.progress;
            if (delta > 0) {
                Thread primary = engine.get(0);
                primary.progress = Math.min(primary.duration, primary.progress + delta);
                writeDisplay();
            }
            return;
        }
        super.setProgress(progress);
    }

    @Override
    public void updateTickSubscription() {
        // 否则同一条逻辑会被 tick 两次。
        if (!ownsTickSubscription()) {
            return;
        }
        if (useNativeRecipeLogic()) {
            super.updateTickSubscription();
            return;
        }
        if (wantsTick()) {
            if (subscription == null || !subscription.isStillSubscribed()) {
                subscription = machine.self().subscribeServerTick(this::serverTick);
                finder.clearCooldowns();
            }
        } else if (subscription != null) {
            subscription.unsubscribe();
            subscription = null;
        }
    }

    private boolean ownsTickSubscription() {
        return machine.getRecipeLogic() == this;
    }

    private boolean wantsTick() {
        if (isSuspend() || !machine.isRecipeLogicAvailable()) {
            return false;
        }
        if (!GTLModularConfig.isThreadingDemandSubscribe()) {
            return true;
        }
        if (engine.size() > 0 || scanForced) {
            return true;
        }
        if (originalActive() && (original.isWorking() || original.isWaiting() || original.isActive())) {
            return true;
        }
        return hasAnyItemOrFluidInput();
    }

    boolean needsWake() {
        if (useNativeRecipeLogic() || !GTLModularConfig.isThreadingDemandSubscribe() || !ownsTickSubscription()) {
            return false;
        }
        if (subscription != null && subscription.isStillSubscribed()) {
            return false;
        }
        return isServerAlive() && wantsTick();
    }

    private void maybeIdleUnsubscribe() {
        if (!GTLModularConfig.isThreadingDemandSubscribe() || !ownsTickSubscription()) {
            return;
        }
        if (originalActive() && (original.isWorking() || original.isWaiting())) {
            return;
        }
        if (engine.size() == 0 && !scanForced && !hasAnyItemOrFluidInput()) {
            updateTickSubscription();
        }
    }

    boolean isServerAlive() {
        var self = machine.self();
        return self != null && self.getLevel() != null && !self.getLevel().isClientSide;
    }

    Object sweepPos() {
        try {
            var self = machine.self();
            return self == null ? "unknown" : self.getPos();
        } catch (Throwable t) {
            return "unknown";
        }
    }

    public void pokeScan() {
        if (useNativeRecipeLogic()) {
            markLastRecipeDirty();
            updateTickSubscription();
            return;
        }
        finder.clearCooldowns();
        engine.pokeOpen();
        diag.onPoke();
        if (originalActive()) {
            original.markLastRecipeDirty();
        }
        scanForced = true;
        updateTickSubscription();
    }

    @Override
    public boolean isActive() {
        if (useNativeRecipeLogic()) {
            return super.isActive();
        }
        return engine.size() > 0 || (originalActive() && original.isActive());
    }

    public int runningBatchCount() {
        return originalActive() ? 0 : engine.size();
    }

    @Override
    public void resetRecipeLogic() {
        super.resetRecipeLogic();
        engine.clear();
        engine.pokeOpen();
        trait.onStructureInvalid();
        if (energyBuffer != null) {
            energyBuffer.flushBack();
        }
        if (original != null) {
            original.resetRecipeLogic();
        }
        finder.reset();
        resetPrefetch();
        diag.resetForReload();
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        if (energyBuffer != null) {
            energyBuffer.flushBack();
        }
        if (original != null) {
            original.saveCustomPersistedData(tag, forDrop);
        }
        super.saveCustomPersistedData(tag, forDrop);
        engine.save(tag);
        if (gridUser != null) {
            tag.putString(TAG_GRID_USER, gridUser.toString());
        }
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        if (energyBuffer != null) {
            energyBuffer.flushBack();
        }
        if (original != null) {
            original.loadCustomPersistedData(tag);
        }
        super.loadCustomPersistedData(tag);
        finder.reset();
        resetPrefetch();
        diag.resetForReload();
        engine.load(tag);
        try {
            String raw = tag.getString(TAG_GRID_USER);
            if (!raw.isEmpty()) {
                gridUser = UUID.fromString(raw);
            }
        } catch (Throwable ignored) {}
    }

    public GTRecipe modifyRecipe(GTRecipe raw) {
        GTRecipe modified = machine.fullModifyRecipe(raw.copy(), ocParams, ocResult);
        if (modified == null) {
            return null;
        }
        // 同样因为不走 super 而失效，所以这里必须自己补这一次。
        // 天然幂等：不会像 setupRecipe 那条路那样对同一对象重复相乘。
        GTRecipe overclocked = ExtendedOverclockLogic.apply(machine.self(), modified);
        return AccelerateHatchLogic.applyIfNeeded(machine.self(), overclocked);
    }

    public Map<RecipeCapability<?>, Object2IntMap<?>> chanceCaches() {
        return getChanceCaches();
    }

    @Override
    public RecipeLogic asRecipeLogic() {
        return this;
    }

    private final class HostImpl implements ConcurrentRecipeEngine.Host {

        @Override
        public IRecipeLogicMachine machine() {
            return ThreadedRecipeLogic.this.machine;
        }

        @Override
        public int slots() {
            return trait.slotCount();
        }

        @Override
        public Thread openThread() {
            GTRecipe recipe = trait.lookupRecipe(new ThreadCharge());
            if (recipe == null) {
                return null;
            }
            if (trait.isIndependentThread() && energyBuffer != null && energyBuffer.prepayEnabled()) {
                long eut = RecipeHelper.getInputEUt(recipe);
                if (eut > 0L && recipe.duration > 0) {
                    long total;
                    try {
                        total = Math.multiplyExact(eut, (long) recipe.duration);
                    } catch (ArithmeticException overflow) {
                        total = Long.MAX_VALUE;
                    }
                    energyBuffer.prepay(total);
                }
            }
            return new Thread(recipe, Thread.nextId());
        }

        @Override
        public boolean tickInputs(Thread thread) {
            return io.tickInputs(thread.recipe);
        }

        @Override
        public void finishOutputs(Thread thread) {
            onBatchFinished(thread.recipe);
            io.finishOutputs(thread.recipe);
        }
    }

    private final class ThreadCharge implements RecipeCharge {

        private GTRecipe recipe;

        @Override
        public boolean check(GTRecipe recipe) {
            this.recipe = recipe;
            return RecipeRunnerHelper.matchRecipeInput(machine, recipe);
        }

        @Override
        public boolean commit() {
            return recipe != null && io.consumeInputs(recipe);
        }

        @Override
        public void rollback() {
            // commit 之前没有副作用；真正的扣料是原子的，失败不留下半份库存。
        }
    }

    protected void onBatchFinished(GTRecipe recipe) {}

    public int runningThreadCount() {
        return originalActive() ? 0 : engine.size();
    }

    public long totalRunsAtOnce() {
        if (originalActive()) {
            return 0L;
        }
        long sum = 0L;
        for (int i = 0; i < engine.size(); i++) {
            sum += engine.get(i).use;
            if (sum < 0) {
                return Long.MAX_VALUE;
            }
        }
        return sum;
    }

    public int threadLimit() {
        return originalActive() ? 1 : trait.slotCount();
    }

    public int runningBatches() {
        return originalActive() ? 0 : engine.size();
    }

    public String diagnosticDetail() {
        return diag.detail();
    }

    public List<BatchView> snapshotBatches() {
        if (originalActive()) {
            return List.of();
        }
        List<BatchView> list = new ArrayList<>(engine.size());
        for (int i = 0; i < engine.size(); i++) {
            Thread batch = engine.get(i);
            list.add(
                new BatchView(
                    batch.recipe,
                    batch.progress,
                    batch.duration,
                    (int) Math.min(Integer.MAX_VALUE, Math.max(1L, batch.use))
                )
            );
        }
        return list;
    }

    public record BatchView(GTRecipe recipe, int progress, int duration, int parallels) {}

    @Override
    public long maxParallel() {
        return originalActive() ? 0L : trait.maxParallel;
    }

    @Override
    public long availableParallel() {
        return originalActive() ? 0L : trait.availableParallel;
    }

    @Override
    public long lastParallel() {
        return originalActive() ? 0L : trait.lastParallel;
    }

    @Override
    public long currentRecipeParallel() {
        return originalActive() ? 0L : trait.currentRecipeParallel();
    }

    @Override
    public long originParallel() {
        return originalActive() ? 0L : trait.originParallel();
    }

    public List<GTRecipe> meCachedCandidates(GTRecipeType type) {
        ObjectSet<GTRecipe> set = new ObjectOpenHashSet<>();
        if (machine.self() instanceof IRecipeCapabilityMachine recipeMachine) {
            for (MEPatternRecipeHandlePart part : recipeMachine.getMEPatternRecipeHandleParts()) {
                if (part == null) {
                    continue;
                }
                ObjectSet<GTRecipe> cached = part.getCachedGTRecipe();
                if (cached != null) {
                    for (GTRecipe recipe : cached) {
                        addCandidate(set, recipe, type);
                    }
                }
            }
        }
        if (machine.self() instanceof IMultiController controller && controller.isFormed()) {
            for (IMultiPart part : controller.getParts()) {
                if (part instanceof IMEPatternPartMachine me) {
                    var slotCache = me.getMETrait().getSlot2RecipesCache();
                    if (slotCache == null) {
                        continue;
                    }
                    for (ObjectSet<GTRecipe> recipes : slotCache.values()) {
                        if (recipes == null) {
                            continue;
                        }
                        for (GTRecipe recipe : recipes) {
                            addCandidate(set, recipe, type);
                        }
                    }
                }
            }
        }
        if (machine.self() instanceof IMultiController controller) {
            for (GTRecipe recipe : AutoRecipePatternCompat.expandedRecipes(controller)) {
                addCandidate(set, recipe, type);
            }
        }
        return new ArrayList<>(set);
    }

    protected void addCandidate(ObjectSet<GTRecipe> set, GTRecipe recipe, GTRecipeType type) {
        if (recipe != null && !recipe.isFuel() && recipe.getType() == type) {
            set.add(recipe);
        }
    }

    protected boolean hasAnyItemOrFluidInput() {
        if (BatchSupport.hasMePatternPart(machine)) {
            return true;
        }
        return hasRealItemOrFluidInput();
    }

    public boolean hasRealItemOrFluidInput() {
        var proxy = machine.getCapabilitiesProxy();
        if (proxy == null) {
            return true;
        }
        var in = proxy.row(IO.IN);
        if (in == null || in.isEmpty()) {
            return false;
        }
        for (var entry : in.entrySet()) {
            var cap = entry.getKey();
            if (cap != ItemRecipeCapability.CAP && cap != FluidRecipeCapability.CAP) {
                continue;
            }
            for (var handler : entry.getValue()) {
                for (Object content : handler.getContents()) {
                    if (content instanceof ItemStack stack) {
                        if (!stack.isEmpty()) {
                            return true;
                        }
                    } else if (content instanceof FluidStack fluid) {
                        if (fluid.getAmount() > 0) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    protected boolean hasWaitingMePattern() {
        return BatchSupport.hasWaitingMePattern(machine);
    }
}
