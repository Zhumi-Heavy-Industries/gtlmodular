package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.ActiveBlock;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.gui.widget.IntInputWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.ITieredMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IDisplayUIMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.misc.EnergyContainerList;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;
import com.gregtechceu.gtceu.api.pattern.MultiblockWorldSavedData;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;
import com.gregtechceu.gtceu.common.machine.multiblock.part.LaserHatchPartMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.lowdragmc.lowdraglib.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import org.gtlcore.gtlcore.api.machine.multiblock.IModularMachineModule;
import org.gtlcore.gtlcore.api.recipe.RecipeResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NanochipModuleMachine extends WorkableElectricMultiblockMachine
    implements IModularMachineModule<NanochipAssemblyComplexMachine, NanochipModuleMachine>,
    IMachineLife,
    IDisplayUIMachine,
    IThreadedRecipeMachine {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        NanochipModuleMachine.class, WorkableMultiblockMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    public static final boolean NAC_MODULE_FORMATION_BY_UPSTREAM = true;

    // 完整的字节码依据与「为什么必须配一个下一 tick 的兑现点」写在主机那一份的长注释里。
    private void confirmFoldedPattern() {
        if (!this.foldDebt) {
            return;
        }
        Level level = getLevel();
        if (level == null || level.isClientSide || !isFormed()) {
            this.foldDebt = false;
            return;
        }
        MultiblockState state = getMultiblockState();
        if (state == null) {
            this.foldDebt = false;
            return;
        }
        if (!getPatternLock().tryLock()) {
            return;
        }
        try {
            if (state.cache == null) {
                this.foldDebt = false;
                return;
            }
            var cacheIterator = state.cache.longIterator();
            while (cacheIterator.hasNext()) {
                BlockPos pos = BlockPos.of(cacheIterator.nextLong());
                if (pos.equals(getPos())) {
                    continue;
                }
                BlockState bs = level.getBlockState(pos);
                if (bs.getBlock() instanceof ActiveBlock || level.getBlockEntity(pos) instanceof IMachineBlockEntity) {
                    continue;
                }
                this.foldDebt = false;
                state.onBlockStateChanged(pos, bs);
                return;
            }
        } finally {
            getPatternLock().unlock();
        }
        this.foldDebt = false;
    }

    private volatile long foldTick = FOLD_NO_TICK;

    private volatile boolean foldValue;

    /** 上一次真判定是「成形」，且之后本 tick 内又被折叠过 ⇒ 下一 tick 必须补一次真判定。 */
    private volatile boolean foldDebt;

    private static final long FOLD_NO_TICK = Long.MIN_VALUE;

    @Override
    public void asyncCheckPattern(long periodID) {
        // 注意：未成形的逐格原因日志必须照旧打，那是玩家唯一能看懂「为什么不成形」的地方。
        super.asyncCheckPattern(periodID);
        if (!isFormed()) {}
    }

    public static final int MIN_DURATION_TICKS = 100;

    private static final Map<MetaMachine, Long> MODULE_EUT = new WeakHashMap<>();
    private long exposedEuPerTick;

    public long getExposedEuPerTick() {
        return hostConnected() && getRecipeLogic() != null && getRecipeLogic().isWorking() ? exposedEuPerTick : 0L;
    }

    public static final double SIMPLE_LOGISTICS_OUTPUT_MULTIPLIER = 1.0D;

    private final NanochipModuleKind kind;

    private final NanochipSplitterRules splitterRules = new NanochipSplitterRules();

    private long lastRouterTick = Long.MIN_VALUE;
    private TickableSubscription routerTickSub;

    @Persisted
    private BlockPos hostPosition;

    private NanochipAssemblyComplexMachine host;

    // 为什么必须同步：GTCEu 的界面文案是在**客户端**由

    @DescSynced
    private boolean syncedHostConnected;

    @DescSynced
    private String syncedHostInfo = "尚未被复合体登记；把它建在复合体基座的模块位上，或先让复合体成形";

    @DescSynced
    private boolean syncedDrawingFromHost;

    @DescSynced
    private int syncedHostTier;

    @DescSynced
    private int syncedWirelessTier;
    @DescSynced
    private long syncedHostMaxInputVoltage;
    @DescSynced
    private long syncedHostStoredEU;
    @DescSynced
    private long syncedHostCapacityEU;

    // 因此这里的模型是：**模块只花自己缓存里的电，缓存由主机每 20 tick 按优先级灌**；

    @DescSynced
    private long syncedBufferEU;

    @DescSynced
    private long bufferCapacityEU;

    public long getBufferEU() {
        return syncedBufferEU;
    }

    public long getBufferCapacityEU() {
        return bufferCapacityEU;
    }

    public void setBufferCapacity(long capacity) {
        if (capacity > bufferCapacityEU) {
            bufferCapacityEU = capacity;
        }
        if (syncedBufferEU > bufferCapacityEU) {
            syncedBufferEU = bufferCapacityEU;
        }
    }

    public void ensureBufferCovers(long fullRecipeEU) {
        if (bufferCapacityEU > 0L && fullRecipeEU > bufferCapacityEU) {
            bufferCapacityEU = fullRecipeEU;
        }
    }

    public long fillBufferEU(long amount) {
        if (amount <= 0L || bufferCapacityEU <= 0L) {
            return 0L;
        }
        long room = bufferCapacityEU - syncedBufferEU;
        long take = Math.min(room, amount);
        if (take <= 0L) {
            return 0L;
        }
        syncedBufferEU += take;
        return take;
    }

    public boolean consumeBufferEU(long amount) {
        if (amount <= 0L) {
            return true;
        }
        if (syncedBufferEU < amount) {
            return false;
        }
        syncedBufferEU -= amount;
        return true;
    }

    public void clearBufferEU() {
        syncedBufferEU = 0L;
    }

    public int energyPriority() {
        final boolean lowPriority = kind == NanochipModuleKind.ASSEMBLY_MATRIX;
        return lowPriority ? -1 : 1;
    }

    @DescSynced
    @Persisted
    private String syncedNacSlots = "";

    public static final int MAX_NAC_SLOTS = 256;

    public String nacSlotsEncoded() {
        return syncedNacSlots;
    }

    /** 服务端：结构状态变化时重建并发布清单（只在**变化**时写字段，避免刷爆同步通道）。 */
    private void publishNacSlots() {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        String encoded = NanochipModuleLink.encodeNacSlots(this);
        if (!encoded.equals(syncedNacSlots)) {
            syncedNacSlots = encoded;
        }
    }

    private void clearNacSlots() {
        Level level = getLevel();
        if (level != null && level.isClientSide) {
            return;
        }
        if (!syncedNacSlots.isEmpty()) {
            syncedNacSlots = "";
        }
    }

    private boolean tickNacSlotHeartbeat() {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return false;
        }
        if (++this.nacSlotHeartbeat % NAC_SLOT_HEARTBEAT_INTERVAL != 0) {
            return false;
        }
        if (!isFormed()) {
            return false;
        }
        int parts = getParts() == null ? 0 : getParts().size();
        if (parts == this.lastNacSlotPartCount) {
            return false;
        }
        int previous = this.lastNacSlotPartCount;
        this.lastNacSlotPartCount = parts;
        publishNacSlots();

        return true;
    }

    private static final int HOST_STATE_REFRESH_INTERVAL = 20;

    private static final int NAC_SLOT_HEARTBEAT_INTERVAL = 20;

    private int nacSlotHeartbeat = -1;

    private int lastNacSlotPartCount = -1;

    private long lastHostStateTick = Long.MIN_VALUE;
    private TickableSubscription hostStateSub;

    public NanochipModuleMachine(IMachineBlockEntity holder, NanochipModuleKind kind) {
        super(holder);
        this.kind = kind;
    }

    public NanochipModuleKind getModuleKind() {
        return kind;
    }

    public NanochipSplitterRules splitterRules() {
        return splitterRules;
    }

    public static final double DEFAULT_IMPURITY_PER_RECIPE = 0.5D;

    @DescSynced
    private double impurity;

    @DescSynced
    private int autoFlushThreshold = 100;

    public double impurity() {
        return impurity;
    }

    public int autoFlushThreshold() {
        return autoFlushThreshold;
    }

    public void setAutoFlushThreshold(int threshold) {
        this.autoFlushThreshold = Math.max(1, Math.min(100, threshold));
    }

    public double impurityEuMultiplier() {
        double y = impurity;
        if (y <= 15.0D) {
            return 1.0D - Math.max(0.0D, (30.0D - 2.0D * y) / 100.0D);
        }
        if (y < 65.0D) {
            return 1.0D;
        }
        return 1.0D + (y - 65.0D) * 0.02D;
    }

    private void onRecipeProduced() {
        if (kind != NanochipModuleKind.BOARD_PROCESSOR) {
            return;
        }
        double step = GTLModularConfig.getNanochipImpurityPerRecipe();
        if (step <= 0.0D) {
            return;
        }
        impurity = Math.min(100.0D, impurity + step);
        if (impurity >= autoFlushThreshold) {
            impurity = 0.0D;
            if (getLevel() != null && !getLevel().isClientSide && GTLModularConfig.isNanochipDebugLogsEnabled()) {}
        }
    }

    public int highestPurifiedWaterGrade() {
        int best = 0;
        for (FluidStack fs : NanochipModuleUpkeep.scanInputFluids(this)) {
            var id = ForgeRegistries.FLUIDS.getKey(fs.getFluid());
            if (id == null) {
                continue;
            }
            Matcher m = PURIFIED_WATER.matcher(id.getPath());
            if (m.matches()) {
                best = Math.max(best, Integer.parseInt(m.group(1)));
            }
        }
        return best;
    }

    private static final Pattern PURIFIED_WATER = Pattern.compile("grade_(\\d+)_purified_water");

    public double waterStrength() {
        int grade = highestPurifiedWaterGrade();
        if (grade <= 0) {
            return 0.0D;
        }
        return Math.min(2.0D, 1.0D + (grade - 1) * (1.0D / 15.0D));
    }

    public int laserHatchTier() {
        int best = 0;
        for (var part : getParts()) {
            MetaMachine m = part.self();
            if (m instanceof LaserHatchPartMachine && m instanceof ITieredMachine tiered) {
                best = Math.max(best, tiered.getTier());
            }
        }
        return best;
    }

    public long laserAmperage() {
        int tier = laserHatchTier();
        return tier <= 0 ? 0L : (256L << (2 * Math.max(0, tier - 6)));
    }

    private transient EnergyContainerList hostEnergyList;

    private transient NanochipModuleLink.HostEnergyContainer hostEnergyRecipeHandler;

    @Override
    public EnergyContainerList getEnergyContainer() {
        EnergyContainerList own = super.getEnergyContainer();
        // 也仍然使用复合体电源，避免“有仓但没电”把主机供电挡掉。
        boolean hostPower = hostConnected() &&
            (GTLModularConfig.isNanochipFreeEnergyEnabled() || GTLModularConfig.isNanochipGridPowerEnabled());
        if (!hostPower && own != null && own.getEnergyCapacity() > 0L) {
            return own;
        }
        NanochipAssemblyComplexMachine host = getHost();
        if (!hostConnected() || host == null) {
            return own;
        }
        if (hostEnergyList == null) {
            hostEnergyList = new EnergyContainerList(List.of(hostEnergyHandler()));
        }
        ensureHostEnergyHandler();
        return hostEnergyList;
    }

    private NanochipModuleLink.HostEnergyContainer hostEnergyHandler() {
        if (hostEnergyRecipeHandler == null) {
            hostEnergyRecipeHandler = new NanochipModuleLink.HostEnergyContainer(this);
        }
        return hostEnergyRecipeHandler;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private void ensureHostEnergyHandler() {
        if (isRemote() || !hostConnected()) {
            return;
        }
        NanochipAssemblyComplexMachine h = getHost();
        if (h == null || !h.isFormed()) {
            return;
        }
        // （那时 getEnergyContainer() 返回它自己的仓，配方 EU 结算也必须只看自己的仓）。
        if (!drawingFromHost()) {
            return;
        }
        try {
            var proxy = this.getCapabilitiesProxy();
            if (proxy == null) {
                return;
            }
            NanochipModuleLink.HostEnergyContainer handler = hostEnergyHandler();
            List existing = (List) proxy.get(IO.IN, EURecipeCapability.CAP);
            List writable;
            if (existing == null) {
                writable = new ArrayList();
                proxy.put(IO.IN, EURecipeCapability.CAP, writable);
            } else if (existing instanceof ArrayList) {
                writable = existing;
            } else {
                writable = new ArrayList(existing);
                proxy.put(IO.IN, EURecipeCapability.CAP, writable);
            }
            if (!writable.contains(handler)) {
                writable.add(handler);
            }
        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] NAC 模块 @{} 注册主机供电处理器失败：{}", getPos(), t.toString());
        }
    }

    public boolean drawingFromHost() {
        if (!hostConnected()) {
            return false;
        }
        if (GTLModularConfig.isNanochipFreeEnergyEnabled() || GTLModularConfig.isNanochipGridPowerEnabled()) {
            return true;
        }
        var own = super.getEnergyContainer();
        return own == null || own.getEnergyCapacity() <= 0L;
    }

    public boolean isHostGridPowered() {
        if (!GTLModularConfig.isNanochipFreeEnergyEnabled() && !GTLModularConfig.isNanochipGridPowerEnabled()) {
            return false;
        }
        return isRemote() ? syncedDrawingFromHost : drawingFromHost();
    }

    @Override
    public int getTier() {
        if (isHostGridPowered()) {
            NanochipAssemblyComplexMachine h = getHost();
            if (h != null) {
                return h.wirelessTier();
            }
            return syncedWirelessTier > 0 ? syncedWirelessTier : GTValues.MAX_TRUE;
        }
        if (drawingFromHost()) {
            NanochipAssemblyComplexMachine host = getHost();
            if (host != null) {
                return host.getTier();
            }
        }
        return super.getTier();
    }

    @Override
    public long getOverclockVoltage() {
        if (isHostGridPowered()) {
            return Long.MAX_VALUE;
        }
        if (drawingFromHost()) {
            NanochipAssemblyComplexMachine host = getHost();
            if (host != null) {
                long v = host.getOverclockVoltage();
                if (v > 0L) {
                    return v;
                }
                long hardened = host.getMaxInputVoltage();
                if (hardened > 0L) {
                    return hardened;
                }
            }
        }
        return super.getOverclockVoltage();
    }

    private transient long lastNoPowerLogTick = Long.MIN_VALUE;

    void logNoOverclockVoltage() {
        Level lv = getLevel();
        if (lv == null || lv.isClientSide) {
            return;
        }
        long now = lv.getGameTime();
        if (lastNoPowerLogTick != Long.MIN_VALUE && now - lastNoPowerLogTick < 100L) {
            return;
        }
        lastNoPowerLogTick = now;
        NanochipAssemblyComplexMachine h = getHost();
        var own = super.getEnergyContainer();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote() && isFormed() && getParts().isEmpty()) {
            getMultiblockState().setError(MultiblockState.UNLOAD_ERROR);
        }
        if (getLevel() != null && !getLevel().isClientSide) {
            this.nacSlotHeartbeat = -1;
            this.lastNacSlotPartCount = -1;
            unsubscribeHostStateTick();
            hostStateSub = subscribeServerTick(this::tickHostState);
            refreshHostSync();
        }
        if (kind.isRouter() && getLevel() != null && !getLevel().isClientSide) {
            unsubscribeRouterTick();
            routerTickSub = subscribeServerTick(this::tickRouter);
        }
    }

    @Override
    public void onUnload() {
        unsubscribeRouterTick();
        unsubscribeHostStateTick();
        super.onUnload();
    }

    private void unsubscribeHostStateTick() {
        if (hostStateSub != null) {
            hostStateSub.unsubscribe();
            hostStateSub = null;
        }
    }

    private void tickHostState() {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        long now = level.getGameTime();
        confirmFoldedPattern();
        tickNacSlotHeartbeat();
        if (lastHostStateTick != Long.MIN_VALUE && now - lastHostStateTick < HOST_STATE_REFRESH_INTERVAL) {
            return;
        }
        lastHostStateTick = now;
        refreshHostSync();
    }

    private void refreshHostSync() {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        NanochipAssemblyComplexMachine h = host;
        boolean connected = hostConnected();
        syncedHostConnected = connected;
        syncedDrawingFromHost = drawingFromHost();
        syncedHostTier = connected && h != null ? h.getTier() : 0;
        syncedWirelessTier = connected && h != null ? h.wirelessTier() : 0;
        syncedHostMaxInputVoltage = connected && h != null ? h.getMaxInputVoltage() : 0L;
        syncedHostStoredEU = connected && h != null ? h.getTotalStoredEU() : 0L;
        syncedHostCapacityEU = connected && h != null ? h.getTotalCapacityEU() : 0L;
        if (connected && h != null) {
            syncedHostInfo = " · " + (h.fullMode() ? "全流程档" : "直通档") + " · 已识别 " + h.formedModuleCount() + " 个模块";
        } else if (h != null) {
            syncedHostInfo = "复合体未成形，或尚未把本机登记进模块集合";
        } else {
            syncedHostInfo = "尚未被复合体登记；复合体成形后会自动登记";
        }
        ensureHostEnergyHandler();
    }

    private void unsubscribeRouterTick() {
        if (routerTickSub != null) {
            routerTickSub.unsubscribe();
            routerTickSub = null;
        }
    }

    private void tickRouter() {
        if (!kind.isRouter()) {
            return;
        }
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        NanochipAssemblyComplexMachine nac = getHost();
        if (!hostConnected() || nac == null || splitterRules.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (lastRouterTick != Long.MIN_VALUE && now - lastRouterTick < 20L) {
            return;
        }
        lastRouterTick = now;
        int signal = level.getBestNeighborSignal(getPos());
        boolean moved = false;
        for (NanochipSplitterRules.Rule rule : splitterRules.rules()) {
            if (!rule.effective()) {
                continue;
            }
            if (rule.redstoneThreshold() > 0 && signal < rule.redstoneThreshold()) {
                continue;
            }
            long amount = nac.vacuumNetwork()
                .transfer(
                    rule.in(),
                    rule.out(),
                    rule.itemFilter(),
                    NanochipSplitterRules.MAX_TRANSFER_PER_RULE
                );
            if (amount > 0L) {
                moved = true;
            }
        }
        if (moved) {
            nac.markVacuumDirty();
        }
    }

    private static final class ModuleRecipeLogic extends RecipeLogic {

        private final NanochipModuleMachine module;

        ModuleRecipeLogic(NanochipModuleMachine module) {
            super(module);
            this.module = module;
        }

        @Override
        public void updateTickSubscription() {}

        @Override
        public void setupRecipe(GTRecipe recipe) {
            super.setupRecipe(NanochipModuleLink.scaleOutputsForSimpleLogistics(module, recipe));
        }

        @Override
        public void onRecipeFinish() {
            NanochipAssemblyComplexMachine host = module.getHost();
            if (host != null && module.hostConnected() && module.kind == NanochipModuleKind.ASSEMBLY_MATRIX) {
                host.recordExternalProduction(getLastRecipe());
            }
            module.onRecipeProduced();
            super.onRecipeFinish();
        }

        @Override
        public void handleRecipeWorking() {
            GTRecipe recipe = getLastRecipe();
            if (recipe == null || !module.drawingFromHost()) {
                super.handleRecipeWorking();
                return;
            }
            NanochipAssemblyComplexMachine host = module.getHost();
            if (host == null || !module.hostConnected() || !host.isWorkingEnabled()) {
                setWaiting(Component.translatable("gtlmodular.recipe.fail.host_unavailable"));
                if (getStatus() == RecipeLogic.Status.WAITING) {
                    doDamping();
                }
                return;
            }
            long perTick = Math.max(
                1L,
                MODULE_EUT.getOrDefault(
                    module, Math.max(1L, RecipeHelper.getInputEUt(recipe))
                )
            );
            if (getProgress() == 0 && module.getLevel() != null && !module.getLevel().isClientSide) {}

            // 无线电网账户。这条路径优先于下面的缓存/主机无限判定。
            // 这里不再自己扣，避免主机/模块两边重复扣。
            if (GTLModularConfig.isNanochipFreeEnergyEnabled() || GTLModularConfig.isNanochipGridPowerEnabled()) {
                setStatus(RecipeLogic.Status.WORKING);
                if (!machine.onWorking()) {
                    interruptRecipe();
                    return;
                }
                progress++;
                totalContinuousRunningTime++;
                return;
            }

            long full = perTick * (long) Math.max(1, recipe.duration);
            // 缓存模型的本意是「起跑前预留整条配方、避免中途断电」；对一个不会断电的无限源，
            final boolean hostUnlimited = host.isEnergySourceEffectivelyUnlimited() ||
                GTLModularConfig.isNanochipFreeEnergyEnabled() ||
                (GTLModularConfig.isNanochipGridPowerEnabled() && host.hasGridPowerIdentity());
            if (getProgress() == 0) {
                module.ensureBufferCovers(full);
                if (module.getBufferEU() < full) {
                    if (!hostUnlimited) {
                        setWaiting(
                            Component.translatable(
                                "gtlmodular.nanochip.module.buffer",
                                FormattingUtil.formatNumbers(full),
                                FormattingUtil.formatNumbers(module.getBufferEU())
                            )
                        );
                        if (getStatus() == RecipeLogic.Status.WAITING) {
                            doDamping();
                        }
                        return;
                    }
                    host.logUnlimitedEnergyAssist("模块起跑缓存判定", full, module.getBufferEU());
                }
            }
            final boolean paidFromBuffer = module.consumeBufferEU(perTick);
            if (paidFromBuffer || hostUnlimited) {
                if (!paidFromBuffer) {
                    host.logUnlimitedEnergyAssist("模块逐 tick 扣电", perTick, module.getBufferEU());
                }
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
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new ModuleThreadedLogic(this);
    }

    @Override
    public int baseThreads() {
        return 1;
    }

    @Override
    public int threadHatchThreads() {
        NanochipAssemblyComplexMachine host = getHost();
        if (host == null || !hostConnected() || !host.isFormed()) {
            return 0;
        }
        return host.threadHatchThreads();
    }

    @Override
    public int parallelMultiplier() {
        return 1;
    }

    @Override
    public boolean usesParallelHatch() {
        return false;
    }

    @Override
    public boolean engineRequiresThreadHatch() {
        return true;
    }

    @Override
    public RecipeLogic createEngineFallbackLogic() {
        return new ModuleRecipeLogic(this);
    }

    @Override
    public GTRecipe fullModifyRecipe(GTRecipe recipe, OCParams params, OCResult result) {
        GTRecipe modified = super.fullModifyRecipe(recipe, params, result);
        if (modified != null && threadHatchThreads() > 0) {
            modified = NanochipModuleLink.scaleOutputsForSimpleLogistics(this, modified);
        }
        return modified;
    }

    private static final class ModuleThreadedLogic extends ThreadedRecipeLogic {

        private final NanochipModuleMachine module;

        ModuleThreadedLogic(NanochipModuleMachine module) {
            super(module);
            this.module = module;
        }

        @Override
        protected void onBatchFinished(GTRecipe recipe) {
            NanochipAssemblyComplexMachine host = module.getHost();
            if (host != null && module.hostConnected() && module.kind == NanochipModuleKind.ASSEMBLY_MATRIX) {
                host.recordExternalProduction(recipe);
            }
            module.onRecipeProduced();
        }
    }

    public static GTRecipe moduleOverclock(
        MetaMachine machine, GTRecipe recipe, OCParams params, OCResult result
    ) {
        return NanochipModuleLink.moduleOverclock(machine, recipe, params, result);
    }

    static void applyOverclockEu(NanochipModuleMachine module, long eut) {
        MODULE_EUT.put(module, Math.max(1L, eut));
        module.exposedEuPerTick = Math.max(1L, eut);
    }

    public static GTRecipe moduleFlexibleOverclock(
        MetaMachine machine, GTRecipe recipe, OCParams params, OCResult result
    ) {
        return NanochipModuleLink.moduleFlexibleOverclock(machine, recipe, params, result);
    }

    // （`SIMPLE_LOGISTICS_OUTPUT_MULTIPLIER` 0.5D → **1.0D**），本节的乘法器因此**恒为空操作**
    // （`>= 1.0D` 短路），下面注释里"配方仍是 count=16 / 乘 0.5 ⇒ 实出 8"是**当时的实况留痕**，

    public boolean hostConnected() {
        return NanochipModuleLink.hostConnected(this);
    }

    public static final boolean NAC_MODULE_ACTIVE_CONNECT = false;

    @Override
    public boolean findAndConnectToHost() {
        if (!NAC_MODULE_ACTIVE_CONNECT) {
            return hostConnected();
        }
        return IModularMachineModule.super.findAndConnectToHost();
    }

    @Override
    public void onConnected(NanochipAssemblyComplexMachine host) {
        refreshHostSync();
    }

    public void onHostLinked() {
        refreshHostSync();
    }

    @Override
    public void onDisconnected() {
        refreshHostSync();
    }

    private void requestHostResync() {
        if (!NAC_MODULE_ACTIVE_CONNECT) {
            return;
        }
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        NanochipAssemblyComplexMachine h = host;
        if (h == null) {
            return;
        }
        h.requestCoalescedResync();
    }

    private boolean loggedFormed;

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        publishNacSlots();
        this.nacSlotHeartbeat = 0;
        this.lastNacSlotPartCount = getParts() == null ? -1 : getParts().size();
        // ⚠️ 必须放在 publishNacSlots() **之后**（`check_ctm_foreign` ⑥ 钉着那条紧邻关系）。
        MultiblockState formedState = getMultiblockState();
        if (formedState != null && formedState.hasError()) {
            formedState.setError(null);
        }
        // 表现就是「拆掉一块仍然显示成型」。addMapping 以控制器坐标为键，重复登记幂等。
        if (getLevel() instanceof ServerLevel formedServerLevel) {
            MultiblockState registerState = getMultiblockState();
            if (registerState != null) {
                MultiblockWorldSavedData.getOrCreate(formedServerLevel).addMapping(registerState);
            }
        }
        requestHostResync();
        boolean linked = hostConnected();
        refreshHostSync();
        if (!loggedFormed) {
            loggedFormed = true;
            Level formedLogLevel = getLevel();
            long formedLogNow = formedLogLevel == null ? 0L : formedLogLevel.getGameTime();
        }
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        clearNacSlots();
        // （否则"失效时 part 数恰好与失效前相同"会让心跳以为没变化而漏掉一次重发）。
        this.lastNacSlotPartCount = -1;
        requestHostResync();
        refreshHostSync();
        if (loggedFormed) {
            loggedFormed = false;
            String detail = NanochipAssemblyComplexMachine.describeStructureFailure(getMultiblockState());
            String invalidReason = detail == null ? "" : detail;
            Level invalidLogLevel = getLevel();
            long invalidLogNow = invalidLogLevel == null ? 0L : invalidLogLevel.getGameTime();
        }
    }

    @Override
    public void onMachineRemoved() {
        NanochipAssemblyComplexMachine h = host;
        setHostPosition(null);
        setHost(null);
        if (NAC_MODULE_ACTIVE_CONNECT && h != null) {
            h.requestCoalescedResync();
        }
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        tag.put("GTLModularSplitterRules", splitterRules.save());
        tag.putDouble("GTLModularImpurity", impurity);
        tag.putInt("GTLModularFlushThreshold", autoFlushThreshold);
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        if (tag.contains("GTLModularSplitterRules")) {
            splitterRules.load(tag.getCompound("GTLModularSplitterRules"));
        }
        impurity = tag.getDouble("GTLModularImpurity");
        if (tag.contains("GTLModularFlushThreshold")) {
            autoFlushThreshold = Math.max(1, Math.min(100, tag.getInt("GTLModularFlushThreshold")));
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
    public NanochipAssemblyComplexMachine getHost() {
        return host;
    }

    @Override
    public void setHost(NanochipAssemblyComplexMachine host) {
        this.host = host;
    }

    @Override
    public Class<NanochipAssemblyComplexMachine> getHostType() {
        return NanochipAssemblyComplexMachine.class;
    }

    @Override
    public BlockPos[] getHostScanPositions() {
        return new BlockPos[0];
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        refreshDisplayFields();
        super.addDisplayText(textList);
    }

    private void refreshDisplayFields() {
        if (!syncedDrawingFromHost) {
            return;
        }
        boolean grid = GTLModularConfig.isNanochipFreeEnergyEnabled() || GTLModularConfig.isNanochipGridPowerEnabled();
        if (grid) {
            NanochipAssemblyComplexMachine h = getHost();
            int wt = h != null ? h.wirelessTier() : syncedWirelessTier;
            this.tier = wt > 0 ? wt : syncedWirelessTier;
        } else {
            this.tier = syncedHostTier;
        }
        if (getLevel() != null && getLevel().isClientSide) {
            this.energyContainer = new EnergyContainerList(
                List.of(
                    new IEnergyContainer() {

                        @Override
                        public long getEnergyStored() {
                            return syncedHostStoredEU;
                        }

                        @Override
                        public long getEnergyCapacity() {
                            return syncedHostCapacityEU;
                        }

                        @Override
                        public long getInputVoltage() {
                            return syncedHostMaxInputVoltage;
                        }

                        @Override
                        public long getInputAmperage() {
                            return 1L;
                        }

                        @Override
                        public long getOutputVoltage() {
                            return 0L;
                        }

                        @Override
                        public long getOutputAmperage() {
                            return 0L;
                        }

                        @Override
                        public boolean inputsEnergy(Direction side) {
                            return false;
                        }

                        @Override
                        public boolean outputsEnergy(Direction side) {
                            return false;
                        }

                        @Override
                        public long acceptEnergyFromNetwork(
                            Direction side, long voltage, long amperage
                        ) {
                            return 0L;
                        }

                        @Override
                        public long changeEnergy(long amount) {
                            return 0L;
                        }
                    }
                )
            );
        }
    }

    static final class SplitterConfigurator implements IFancyConfigurator {

        private final NanochipModuleMachine machine;

        SplitterConfigurator(NanochipModuleMachine machine) {
            this.machine = machine;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.nanochip.splitter.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return new ResourceTexture("gtceu:textures/item/portable_debug_scanner.png");
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable("gtlmodular.nanochip.splitter.title"));
        }

        private static IGuiTexture swatch(NanochipColor color, boolean selected) {
            ColorRectTexture rect = new ColorRectTexture();
            rect.color = 0xFF000000 | color.textColor();
            return selected ? new GuiTextureGroup(rect, new ColorBorderTexture(1, 0xFFFFFFFF)) : rect;
        }

        @Override
        public Widget createConfigurator() {
            int w = 156;
            int rowH = 22;
            WidgetGroup group = new WidgetGroup(0, 0, w, 18 + NanochipSplitterRules.MAX_RULES * rowH + 24);
            group.addWidget(
                new LabelWidget(
                    4,
                    2,
                    Component.translatable(
                        "gtlmodular.nanochip.splitter.header",
                        NanochipSplitterRules.MAX_RULES
                    )
                        .getString()
                )
            );

            List<NanochipSplitterRules.Rule> rules = machine.splitterRules().rules();
            for (int i = 0; i < rules.size(); i++) {
                NanochipSplitterRules.Rule rule = rules.get(i);
                int y = 16 + i * rowH;
                group.addWidget(
                    new ButtonWidget(
                        2,
                        y,
                        18,
                        18,
                        swatch(rule.in(), true),
                        data -> rule.cycleIn()
                    )
                        .setHoverTooltips(
                            Component.translatable(
                                "gtlmodular.nanochip.splitter.in",
                                rule.in().nameZh()
                            )
                        )
                );
                group.addWidget(new LabelWidget(21, y + 5, "→"));
                group.addWidget(
                    new ButtonWidget(
                        30,
                        y,
                        18,
                        18,
                        swatch(rule.out(), true),
                        data -> rule.cycleOut()
                    )
                        .setHoverTooltips(
                            Component.translatable(
                                "gtlmodular.nanochip.splitter.out",
                                rule.out().nameZh()
                            )
                        )
                );
                // 物品过滤：在「不限 + 输入通道里现有的物品」之间循环，避免手打 id
                group.addWidget(
                    new ButtonWidget(
                        52,
                        y,
                        56,
                        18,
                        buttonTexture(filterLabel(rule).getString()),
                        data -> cycleFilter(rule)
                    )
                        .setHoverTooltips(
                            Component.translatable(
                                "gtlmodular.nanochip.splitter.filter.tip"
                            )
                        )
                );
                group.addWidget(
                    new IntInputWidget(
                        112,
                        y,
                        22,
                        18,
                        rule::redstoneThreshold,
                        rule::setRedstoneThreshold
                    )
                        .setMin(0)
                        .setMax(15)
                        .setHoverTooltips(
                            Component.translatable(
                                "gtlmodular.nanochip.splitter.redstone.tip"
                            )
                        )
                );
                group.addWidget(
                    new ButtonWidget(
                        136,
                        y,
                        18,
                        18,
                        new ColorRectTexture(0x40FF5555),
                        data -> {
                            machine.splitterRules().removeRule(rules.indexOf(rule));
                            machine.scheduleRenderUpdate();
                        }
                    )
                        .setHoverTooltips(
                            Component.translatable(
                                "gtlmodular.nanochip.splitter.remove"
                            )
                        )
                );
            }
            group.addWidget(
                new ButtonWidget(
                    2,
                    16 + NanochipSplitterRules.MAX_RULES * rowH,
                    80,
                    18,
                    buttonTexture(
                        Component.translatable("gtlmodular.nanochip.splitter.add")
                            .getString()
                    ),
                    data -> {
                        machine.splitterRules().addRule();
                        machine.scheduleRenderUpdate();
                    }
                )
            );
            group.addWidget(
                new LabelWidget(
                    88,
                    20 + NanochipSplitterRules.MAX_RULES * rowH,
                    Component.translatable("gtlmodular.nanochip.splitter.hint")
                        .getString()
                )
            );
            return group;
        }

        private static IGuiTexture buttonTexture(String text) {
            return new GuiTextureGroup(GuiTextures.BUTTON, new TextTexture(text));
        }

        private Component filterLabel(NanochipSplitterRules.Rule rule) {
            String filter = rule.itemFilter();
            return Component.literal(filter == null || filter.isBlank() ? "不限" : shortName(filter));
        }

        private static String shortName(String id) {
            String s = id;
            int colon = s.indexOf(':');
            if (colon >= 0) {
                s = s.substring(colon + 1);
            }
            return s.length() > 18 ? s.substring(0, 17) + "…" : s;
        }

        private void cycleFilter(NanochipSplitterRules.Rule rule) {
            NanochipAssemblyComplexMachine host = machine.getHost();
            List<String> candidates = new ArrayList<>();
            candidates.add("");
            if (host != null && host.isFormed()) {
                for (ItemStack proto : host.vacuumNetwork().prototypesOf(rule.in())) {
                    var id = ForgeRegistries.ITEMS.getKey(proto.getItem());
                    if (id != null && !candidates.contains(id.toString())) {
                        candidates.add(id.toString());
                    }
                }
            }
            String current = rule.itemFilter() == null ? "" : rule.itemFilter();
            int index = candidates.indexOf(current);
            rule.setFilter(candidates.get((index + 1) % candidates.size()));
        }
    }
}
