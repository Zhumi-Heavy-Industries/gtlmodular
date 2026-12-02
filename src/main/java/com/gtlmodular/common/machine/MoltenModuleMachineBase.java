package com.gtlmodular.common.machine;

import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.misc.EnergyContainerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.content.ContentModifier;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import com.gtladd.gtladditions.api.machine.IWirelessThreadModifierParallelMachine;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.machine.engine.BatchDiagnostics;
import com.gtlmodular.common.machine.engine.BatchFinder;
import com.gtlmodular.common.machine.engine.ConcurrentRecipeEngine;
import com.gtlmodular.common.machine.engine.CrossRecipeTrait;
import com.gtlmodular.common.machine.engine.IBatchLogicOwner;
import com.gtlmodular.common.machine.engine.IThreadBatchLogic;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.RecipeCharge;
import com.gtlmodular.common.machine.engine.Thread;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.gtlmodular.common.machine.fuel.AccelerateHatchLogic;
import com.gtlmodular.common.machine.fuel.DualFluidTax;
import com.gtlmodular.common.machine.fuel.ExtendedOverclockLogic;
import com.gtlmodular.common.machine.thread.IThreadHatchPart;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import org.gtlcore.gtlcore.api.machine.multiblock.CoilWorkableElectricMultipleRecipesMachine;
import org.gtlcore.gtlcore.api.machine.multiblock.IModularMachineModule;
import org.gtlcore.gtlcore.api.recipe.IGTRecipe;
import org.gtlcore.gtlcore.api.recipe.IParallelLogic;
import org.gtlcore.gtlcore.api.recipe.RecipeResult;
import org.gtlcore.gtlcore.api.recipe.RecipeRunnerHelper;
import org.gtlcore.gtlcore.common.machine.trait.MultipleRecipesLogic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

public abstract class MoltenModuleMachineBase<M extends MoltenModuleMachineBase<M>>
    extends CoilWorkableElectricMultipleRecipesMachine
    implements IModularMachineModule<MoltenModuleHostMachine, M>,
    IMachineLife,
    IThreadedRecipeMachine,
    IWirelessThreadModifierParallelMachine {

    /** 同步字段（原价/实付 EUt）必须挂到自己的 ManagedFieldHolder 上才会同步到客户端。 */
    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        MoltenModuleMachineBase.class, WorkableMultiblockMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @DescSynced
    private long syncedRawEut;

    @DescSynced
    private long syncedPaidEut;

    public long getSyncedRawEut() {
        return syncedRawEut;
    }

    public long getSyncedPaidEut() {
        return syncedPaidEut;
    }

    @DescSynced
    private String syncedEngineSummary = "";

    public String getSyncedEngineSummary() {
        return syncedEngineSummary;
    }

    public void setEngineSummary(String summary) {
        if (getLevel() == null || getLevel().isClientSide) {
            return;
        }
        this.syncedEngineSummary = summary == null ? "" : summary;
    }

    @DescSynced
    private int lastTempFailRequired = Integer.MIN_VALUE;

    @DescSynced
    private int lastTempFailCoilTemp = Integer.MIN_VALUE;

    @DescSynced
    private int lastTempFailMax = Integer.MIN_VALUE;

    public void recordTemperatureFailure(int required, int coilTemp, int maxTemperature) {
        if (getLevel() == null || getLevel().isClientSide) {
            return;
        }
        lastTempFailRequired = required;
        lastTempFailCoilTemp = coilTemp;
        lastTempFailMax = maxTemperature;
    }

    public int getLastTempFailRequired() {
        return lastTempFailRequired;
    }

    public int getLastTempFailCoilTemp() {
        return lastTempFailCoilTemp;
    }

    public int getLastTempFailMax() {
        return lastTempFailMax;
    }

    private static final int HOST_SCAN_R = 96;
    private static final int HOST_SCAN_VER = 64;

    private BlockPos hostPosition;
    private MoltenModuleHostMachine host;

    private transient EnergyContainerList hostEnergyList;

    public MoltenModuleMachineBase(IMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new MoltenModuleRecipeLogic(this, EBF_CHECK);
    }

    public int threadHatchThreads() {
        long total = 0L;
        for (IMultiPart part : getParts()) {
            if (part instanceof IThreadHatchPart hatch) {
                total += Math.max(0, hatch.getThreads());
                if (total >= Integer.MAX_VALUE) {
                    return Integer.MAX_VALUE;
                }
            }
        }
        return (int) total;
    }

    public boolean threadHatchRepeatedRecipes() {
        for (IMultiPart part : getParts()) {
            if (part instanceof IThreadHatchPart hatch && !hatch.isRepeatedRecipes()) {
                return false;
            }
        }
        return true;
    }

    public int engineThreads() {
        return threadHatchThreads();
    }

    public int engineParallelPerBatch() {
        return 1;
    }

    public long parallelLimitPerBatch() {
        return engineParallelPerBatch();
    }

    public boolean usesGtoOverclockModel() {
        return false;
    }

    @Override
    public int baseThreads() {
        return 1;
    }

    @Override
    public int parallelMultiplier() {
        return Math.max(1, engineParallelPerBatch());
    }

    @Override
    public boolean usesParallelHatch() {
        return false;
    }

    @Override
    public boolean threadHatchIndependent() {
        for (IMultiPart part : getParts()) {
            if (part instanceof IThreadHatchPart hatch && hatch.isIndependentThread()) {
                return true;
            }
        }
        return false;
    }

    public final boolean engineActive() {
        return engineThreads() > 0;
    }

    public final boolean engineDedupe() {
        return !threadHatchRepeatedRecipes();
    }

    public final boolean engineCrossTable() {
        return true;
    }

    public final boolean engineIndependent() {
        return threadHatchIndependent();
    }

    public long engineRawEut(GTRecipe recipe) {
        return RecipeHelper.getInputEUt(recipe);
    }

    public long enginePaidEut(GTRecipe recipe) {
        long raw = engineRawEut(recipe);
        MoltenModuleHostMachine h = getHost();
        double discount = h == null ? 0.0D : h.getModuleEnergyDiscount();
        return discount > 0.0D ? Math.max(0L, Math.round(raw * (1.0D - discount))) : raw;
    }

    public boolean requestHostEnergy(long amount) {
        MoltenModuleHostMachine h = getHost();
        return h != null && h.requestEnergy(amount);
    }

    public void updateSyncedEut(long raw, long paid) {
        if (getLevel() == null || getLevel().isClientSide) {
            return;
        }
        syncedRawEut = raw;
        syncedPaidEut = paid;
    }

    public boolean isHostReady() {
        MoltenModuleHostMachine h = getHost();
        return h != null && h.isFormed() && h.isWorkingEnabled();
    }

    protected static class MoltenModuleRecipeLogic extends MultipleRecipesLogic
        implements IThreadBatchLogic, IBatchLogicOwner {

        private final MoltenModuleMachineBase<?> module;

        private final ConcurrentRecipeEngine engine = new ConcurrentRecipeEngine();

        private final BatchDiagnostics diag;
        private final CrossRecipeTrait trait;
        private final BatchFinder finder;

        private long lastSummaryTick = Long.MIN_VALUE;
        private int lastSummarySize = -1;

        protected MoltenModuleRecipeLogic(
            MoltenModuleMachineBase<?> module,
            BiPredicate<CompoundTag, IRecipeLogicMachine> dataCheck
        ) {
            super(module, dataCheck);
            this.module = module;
            this.diag = new BatchDiagnostics(module);
            this.trait = new CrossRecipeTrait(module, module, engine);
            this.finder = new BatchFinder(module, this, engine, diag, trait);
            this.trait.attachFinder(finder);
        }

        @Override
        public RecipeLogic asRecipeLogic() {
            return this;
        }

        @Override
        public Map<RecipeCapability<?>, Object2IntMap<?>> chanceCaches() {
            return getChanceCaches();
        }

        @Override
        public boolean hasRealItemOrFluidInput() {
            return true;
        }

        @Override
        public boolean crossTableScan() {
            return module.engineCrossTable();
        }

        @Override
        public boolean usesStandardParallel() {
            return false;
        }

        @Override
        public boolean acceptsCandidate(GTRecipe raw) {
            if (IGTRecipe.of(raw).getEuTier() > getMachine().getTier()) {
                return false;
            }
            if (!raw.checkConditions(this).isSuccess()) {
                return false;
            }
            BiPredicate<CompoundTag, IRecipeLogicMachine> check = getDataCheck();
            return check == null || check.test(raw.data, machine);
        }

        @Override
        public GTRecipe prepareBatch(GTRecipe raw) {
            return new EngineHost().prepareBatch(raw);
        }

        @Override
        public int runningBatches() {
            return engine.size();
        }

        @Override
        public int threadLimit() {
            return trait.slotCount();
        }

        @Override
        public long maxParallel() {
            return trait.maxParallel;
        }

        @Override
        public long availableParallel() {
            return trait.availableParallel;
        }

        @Override
        public long lastParallel() {
            return trait.lastParallel;
        }

        @Override
        public long currentRecipeParallel() {
            return trait.currentRecipeParallel();
        }

        @Override
        public long originParallel() {
            return trait.originParallel();
        }

        @Override
        public List<ThreadedRecipeLogic.BatchView> snapshotBatches() {
            List<ThreadedRecipeLogic.BatchView> list = new ArrayList<>(engine.size());
            for (int i = 0; i < engine.size(); i++) {
                Thread batch = engine.get(i);
                list.add(
                    new ThreadedRecipeLogic.BatchView(
                        batch.recipe,
                        batch.progress,
                        batch.duration,
                        (int) Math.min(Integer.MAX_VALUE, Math.max(1L, batch.use))
                    )
                );
            }
            return list;
        }

        @Override
        public void serverTick() {
            if (!module.engineActive()) {
                if (engine.size() > 0) {
                    engine.clear();
                    finder.reset();
                    trait.onStructureInvalid();
                    module.setEngineSummary("");
                }
                super.serverTick();
                return;
            }
            if (isSuspend()) {
                return;
            }
            if (engine.size() > 0 && !machine.onWorking()) {
                setWaiting(null);
                return;
            }
            EngineHost host = new EngineHost();
            finder.beginTick();
            engine.tick(host);
            diag.logIdle(module.engineCrossTable(), engine.size());
            if (engine.size() > 0) {
                Thread primary = engine.get(0);
                this.lastRecipe = primary.recipe;
                this.progress = primary.progress;
                this.duration = primary.duration;
                if (host.advanced || host.started) {
                    setStatus(Status.WORKING);
                    totalContinuousRunningTime++;
                } else if (host.waitReason != null) {
                    setWaiting(host.waitReason);
                }
            } else {
                this.progress = 0;
                this.duration = 0;
                if (!isIdle()) {
                    setStatus(Status.IDLE);
                }
            }
            updateEngineSummary();
        }

        private final class EngineHost implements ConcurrentRecipeEngine.Host {

            private boolean advanced;
            private boolean started;

            /** 本 tick 的等待原因（电量/主机不可用）。 */
            private Component waitReason;

            @Override
            public IRecipeLogicMachine machine() {
                return MoltenModuleRecipeLogic.this.machine;
            }

            @Override
            public int slots() {
                return trait.slotCount();
            }

            @Override
            public Thread openThread() {
                GTRecipe recipe = trait.lookupRecipe(
                    new RecipeCharge() {

                        private GTRecipe reserved;

                        @Override
                        public boolean check(GTRecipe recipe) {
                            this.reserved = recipe;
                            return RecipeRunnerHelper.matchRecipeInput(machine, recipe);
                        }

                        @Override
                        public boolean commit() {
                            return reserved != null && EngineHost.this.consumeInputs(reserved);
                        }

                        @Override
                        public void rollback() {}
                    }
                );
                return recipe == null ? null : new Thread(recipe, Thread.nextId());
            }

            private GTRecipe prepareBatch(GTRecipe raw) {
                GTRecipe modified = machine.fullModifyRecipe(raw.copy(), ocParams, ocResult);
                // The threaded path bypasses RecipeLogic#setupRecipe.
                modified = ExtendedOverclockLogic.apply(machine.self(), modified);
                modified = AccelerateHatchLogic.applyIfNeeded(machine.self(), modified);
                if (modified == null) {
                    return null;
                }
                boolean gtoOverclock = module.usesGtoOverclockModel();
                long overclock = gtoOverclock ? 0L : getMachine().getOverclockVoltage();
                if (!gtoOverclock && overclock <= 0) {
                    return null;
                }
                long limit = gtoOverclock ? remainingGtoParallel() : trait.parallelBudget();
                if (limit <= 0L) {
                    return null;
                }
                long parallel = IParallelLogic.getMaxParallel(machine, modified, limit);
                if (parallel <= 0) {
                    return null;
                }
                GTRecipe recipe = parallel > 1 ? modified.copy(
                    ContentModifier.multiplier((double) parallel), false
                ) : modified;
                IGTRecipe.of(recipe).setRealParallels(parallel);
                recipe = IParallelLogic.getRecipeOutputChance(machine, recipe);
                if (!RecipeRunnerHelper.matchRecipeInput(machine, recipe)) {
                    return null;
                }
                if (!gtoOverclock) {
                    foldParallelIntoDuration(recipe, overclock);
                }
                IGTRecipe.of(recipe).setHasTick(true);
                return recipe;
            }

            private long remainingGtoParallel() {
                long limit = Math.max(1L, module.parallelLimitPerBatch());
                if (!module.engineIndependent()) {
                    for (int i = 0; i < engine.size() && limit > 0L; i++) {
                        Thread running = engine.get(i);
                        long parallel = IGTRecipe.of(running.recipe).getRealParallels();
                        limit -= Math.min(limit, Math.max(running.use, parallel));
                    }
                }
                return limit;
            }

            private void foldParallelIntoDuration(GTRecipe recipe, long overclock) {
                double totalEu = getTotalEuOfRecipe(recipe) * getEuMultiplier();
                double ratio = totalEu / (double) overclock;
                long tickEu = ratio > 20.0D ? overclock : (long) ((double) overclock * ratio / 20.0D);
                recipe.duration = (int) Math.max(1.0D, Math.round(Math.max(ratio, 20.0D)));
                recipe.tickInputs.put(
                    EURecipeCapability.CAP,
                    List.of(new Content(Math.max(1L, tickEu), 10000, 10000, 0, null, null))
                );
            }

            private boolean consumeInputs(GTRecipe recipe) {
                if (!machine.beforeWorking(recipe)) {
                    return false;
                }
                recipe.preWorking(machine);
                if (!RecipeRunnerHelper.handleRecipeInput(machine, recipe)) {
                    machine.afterWorking();
                    return false;
                }
                started = true;
                return true;
            }

            @Override
            public boolean tickInputs(Thread thread) {
                GTRecipe recipe = thread.recipe;
                if (!module.isHostReady()) {
                    waitReason = Component.translatable("gtlmodular.recipe.fail.host_unavailable");
                    return false;
                }
                long raw = module.engineRawEut(recipe);
                long paid = module.enginePaidEut(recipe);
                module.updateSyncedEut(raw, paid);
                if (!module.requestHostEnergy(paid)) {
                    waitReason = RecipeResult.FAIL_NO_ENOUGH_EU_IN.reason();
                    return false;
                }
                advanced = true;
                return true;
            }

            @Override
            public void finishOutputs(Thread thread) {
                GTRecipe recipe = thread.recipe;
                machine.afterWorking();
                recipe.postWorking(machine);
                RecipeRunnerHelper.handleRecipeOutput(machine, recipe);
            }
        }

        private void updateEngineSummary() {
            long now = machine.self().getOffsetTimer();
            int size = engine.size();
            if (now == lastSummaryTick) {
                return;
            }
            if (size == lastSummarySize && now % 10L != 0L) {
                return;
            }
            lastSummaryTick = now;
            lastSummarySize = size;
            StringBuilder sb = new StringBuilder();
            sb.append("上限 ").append(threadLimit()).append(" · 在用 ").append(size);
            int shown = Math.min(4, size);
            for (int i = 0; i < shown; i++) {
                Thread batch = engine.get(i);
                sb.append('\n')
                    .append(i + 1)
                    .append(". ")
                    .append(shortRecipeName(batch.recipe))
                    .append(' ')
                    .append(
                        batch.duration <= 0 ? 0 : Math.min(100, batch.progress * 100 / batch.duration)
                    )
                    .append('%');
            }
            if (size > shown) {
                sb.append("\n…还有 ").append(size - shown).append(" 条");
            }
            module.setEngineSummary(sb.toString());
        }

        private static String shortRecipeName(GTRecipe recipe) {
            if (recipe == null || recipe.getId() == null) {
                return "?";
            }
            String path = recipe.getId().getPath();
            return path.length() > 28 ? path.substring(0, 28) + "…" : path;
        }

        @Override
        public void handleRecipeWorking() {
            GTRecipe recipe = lastRecipe;
            if (recipe == null) {
                return;
            }
            if (!module.isHostReady()) {
                setWaiting(Component.translatable("gtlmodular.recipe.fail.host_unavailable"));
                if (getStatus() == RecipeLogic.Status.WAITING) {
                    doDamping();
                }
                return;
            }
            long raw = module.engineRawEut(recipe);
            long eut = module.enginePaidEut(recipe);
            module.updateSyncedEut(raw, eut);
            boolean granted = module.requestHostEnergy(eut);
            if (granted) {
                setStatus(RecipeLogic.Status.WORKING);
                if (!machine.onWorking()) {
                    interruptRecipe();
                    return;
                }
                progress++;
                totalContinuousRunningTime++;
            } else {
                setWaiting(RecipeResult.FAIL_NO_ENOUGH_EU_IN.reason());
                if (getStatus() == RecipeLogic.Status.WAITING) {
                    doDamping();
                }
            }
        }

        @Override
        public void resetRecipeLogic() {
            super.resetRecipeLogic();
            engine.clear();
            finder.reset();
            trait.onStructureInvalid();
        }

        @Override
        public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
            super.saveCustomPersistedData(tag, forDrop);
            engine.save(tag);
        }

        @Override
        public void loadCustomPersistedData(CompoundTag tag) {
            super.loadCustomPersistedData(tag);
            finder.reset();
            // 否则重进存档会把独立线程批次全丢掉；成形后第一个 serverTick 若没装线程仓会自动清。
            engine.load(tag);
        }
    }

    @Override
    public EnergyContainerList getEnergyContainer() {
        if (hostEnergyList == null) {
            hostEnergyList = new EnergyContainerList(List.of(new HostEnergyContainer(this)));
        }
        return hostEnergyList;
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        MoltenModuleHostMachine h = getHost();
        boolean hostLive = h != null && h.isFormed();
        EnergyContainerList live = hostLive ? new EnergyContainerList(List.of(new HostEnergyContainer(this))) : null;
        this.energyContainer = live;
        this.tier = hostLive ? h.getTier() : 0;
        hostEnergyList = live;
        super.addDisplayText(textList);
        addHostPowerLine(textList);
        addEngineLine(textList);
    }

    protected void addEngineLine(List<Component> textList) {
        String summary = syncedEngineSummary;
        if (summary == null || summary.isEmpty()) {
            return;
        }
        String[] lines = summary.split("\n");
        textList.add(
            Component.literal("独立线程: ")
                .append(Component.literal(lines[0]).withStyle(ChatFormatting.AQUA))
                .withStyle(ChatFormatting.GRAY)
        );
        for (int i = 1; i < lines.length; i++) {
            textList.add(Component.literal("  " + lines[i]).withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    protected void addHostPowerLine(List<Component> textList) {
        MoltenModuleHostMachine h = getHost();
        boolean linked = h != null && h.isFormed();
        if (!linked) {
            textList.add(
                Component.translatable("gtlmodular.gui.molten.host_unlinked")
                    .withStyle(ChatFormatting.RED)
            );
            return;
        }
        textList.add(
            Component.translatable("gtlmodular.gui.molten.host_linked")
                .withStyle(ChatFormatting.GREEN)
        );
        textList.add(
            Component.translatable(
                "gtlmodular.gui.molten.stored",
                FormattingUtil.formatNumbers(h.getTotalStoredEU()),
                FormattingUtil.formatNumbers(h.getTotalCapacityEU())
            )
        );
        textList.add(
            Component.translatable(
                "gtlmodular.gui.molten.energy_actual",
                FormattingUtil.formatNumbers(syncedRawEut),
                FormattingUtil.formatNumbers(syncedPaidEut)
            )
        );
        int discount = MoltenModuleHostMachine.discountPercentForTemperature(h.getSyncedCoilTemperature());
        if (discount > 0)
            textList.add(Component.translatable("gtlmodular.gui.molten.discount", discount));
        if (getRecipeLogic() != null) {
            for (Component reason : getRecipeLogic().getFancyTooltip()) {
                textList.add(reason.copy().withStyle(ChatFormatting.RED));
            }
        }
    }

    @Override
    public ICoilType getCoilType() {
        ICoilType own = super.getCoilType();
        if (own != null) {
            return own;
        }
        MoltenModuleHostMachine h = getHost();
        return (h != null && h.isFormed()) ? h.getCoilType() : null;
    }

    public int getCoilTemperature() {
        ICoilType coil = getCoilType();
        return coil == null ? 0 : coil.getCoilTemperature();
    }

    public int hostCoilTemperature() {
        MoltenModuleHostMachine h = getHost();
        if (h == null || !h.isFormed()) {
            return 0;
        }
        int synced = h.getSyncedCoilTemperature();
        return synced > 0 ? synced : h.getCoilTemperature();
    }

    public static final int MV_TIER = 2;

    public static final int TEMPERATURE_PER_VOLTAGE_TIER = 100;

    public int temperatureTierBonusLevels() {
        return Math.max(0, getTier() - MV_TIER);
    }

    public int temperatureTierBonus() {
        return temperatureTierBonusLevels() * TEMPERATURE_PER_VOLTAGE_TIER;
    }

    public int effectiveTemperature() {
        return hostCoilTemperature() + temperatureTierBonus();
    }

    public void onHostLinked() {}

    public static String trimNumber(double value) {
        if (!Double.isInfinite(value) && value == Math.floor(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }

    public static void appendFluidTaxTooltip(List<Component> lines) {
        Component amount = Component.literal(String.valueOf(GTLModularConfig.getIvBaselineMbPerSecond()))
            .withStyle(ChatFormatting.GOLD);
        Component multiplier = Component.literal(trimNumber(GTLModularConfig.getPerTierMultiplier()))
            .withStyle(ChatFormatting.GOLD);
        lines.add(
            Component.translatable(
                "gtlmodular.module.tooltip.tax",
                amount,
                DualFluidTax.lavaDisplayName(),
                amount.copy(),
                DualFluidTax.blazeDisplayName(),
                multiplier
            )
                .withStyle(ChatFormatting.GRAY)
        );
    }

    @Override
    public int getTier() {
        MoltenModuleHostMachine h = getHost();
        return (h != null && h.isFormed()) ? h.getTier() : 0;
    }

    @Override
    public long getOverclockVoltage() {
        MoltenModuleHostMachine h = getHost();
        return (h != null && h.isFormed()) ? h.getOverclockVoltage() : 0;
    }

    private static final class HostEnergyContainer implements IEnergyContainer {

        private final MoltenModuleMachineBase<?> module;

        HostEnergyContainer(MoltenModuleMachineBase<?> module) {
            this.module = module;
        }

        private MoltenModuleHostMachine h() {
            MoltenModuleHostMachine h = module.getHost();
            return (h != null && h.isFormed()) ? h : null;
        }

        @Override
        public long getEnergyStored() {
            MoltenModuleHostMachine h = h();
            return h == null ? 0 : h.getTotalStoredEU();
        }

        @Override
        public long getEnergyCapacity() {
            MoltenModuleHostMachine h = h();
            return h == null ? 0 : h.getTotalCapacityEU();
        }

        @Override
        public long getInputVoltage() {
            MoltenModuleHostMachine h = h();
            return h == null ? 0 : h.getMaxInputVoltage();
        }

        @Override
        public long getInputAmperage() {
            return 1;
        }

        @Override
        public boolean inputsEnergy(Direction side) {
            return false;
        }

        @Override
        public long acceptEnergyFromNetwork(Direction side, long amount, long voltage) {
            return 0;
        }

        @Override
        public long changeEnergy(long amount) {
            if (amount < 0) {
                long need = -amount;
                MoltenModuleHostMachine h = h();
                if (h != null && h.consumeEU(need)) {
                    return -need;
                }
                return 0;
            }
            return 0;
        }
    }

    @Override
    public BlockPos getHostPosition() {
        return hostPosition;
    }

    @Override
    public void setHostPosition(BlockPos hostPosition) {
        this.hostPosition = hostPosition;
    }

    @Override
    public MoltenModuleHostMachine getHost() {
        return host;
    }

    @Override
    public void setHost(MoltenModuleHostMachine host) {
        this.host = host;
    }

    @Override
    public Class<MoltenModuleHostMachine> getHostType() {
        return MoltenModuleHostMachine.class;
    }

    @Override
    public BlockPos[] getHostScanPositions() {
        return new BlockPos[0];
    }

    @Override
    public boolean findAndConnectToHost() {
        Level lv = getLevel();
        if (!(lv instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (isConnectedToHost() && getHost() != null && getHost().isFormed()) {
            return true;
        }
        BlockPos c = getPos();
        int cx = c.getX(), cy = c.getY(), cz = c.getZ();
        int x0 = cx - HOST_SCAN_R, x1 = cx + HOST_SCAN_R;
        int y0 = cy - HOST_SCAN_VER, y1 = cy + HOST_SCAN_VER;
        int z0 = cz - HOST_SCAN_R, z1 = cz + HOST_SCAN_R;
        MoltenModuleHostMachine best = null;
        double bestDist = Double.MAX_VALUE;
        for (int chx = x0 >> 4; chx <= x1 >> 4; chx++) {
            for (int chz = z0 >> 4; chz <= z1 >> 4; chz++) {
                LevelChunk chunk = serverLevel.getChunkSource().getChunkNow(chx, chz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : new ArrayList<>(chunk.getBlockEntities().values())) {
                    BlockPos p = be.getBlockPos();
                    if (
                        p.getX() < x0 || p.getX() > x1 || p.getY() < y0 || p.getY() > y1 || p.getZ() < z0 ||
                            p.getZ() > z1
                    ) {
                        continue;
                    }
                    if (!(MetaMachine.getMachine(lv, p) instanceof MoltenModuleHostMachine h)) {
                        continue;
                    }
                    if (!h.isFormed() || h.exceedsModuleLimit()) {
                        continue;
                    }
                    double dist = p.distSqr(c);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = h;
                    }
                }
            }
        }
        if (best == null) {
            return false;
        }
        connectToHost(best);
        onHostLinked();
        // 模块自连主机这条路径同样要触发 AE 无线广播（与主机侧 scanModules 的调用等价、幂等）
        best.onModuleConnected(this);
        return true;
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        findAndConnectToHost();
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        MoltenModuleHostMachine host = getHost();
        removeFromHost(host);
        if (host != null) {
            host.onModuleDisconnected(this);
        }
    }

    @Override
    public void onMachineRemoved() {
        MoltenModuleHostMachine host = getHost();
        removeFromHost(host);
        if (host != null) {
            host.onModuleDisconnected(this);
        }
    }
}
