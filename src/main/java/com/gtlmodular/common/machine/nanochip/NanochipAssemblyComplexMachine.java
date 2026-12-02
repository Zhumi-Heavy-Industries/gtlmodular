package com.gtlmodular.common.machine.nanochip;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.block.ActiveBlock;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IDisplayUIMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.misc.EnergyContainerList;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;
import com.gregtechceu.gtceu.api.pattern.MultiblockWorldSavedData;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.RecipeHelper;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.SizedIngredient;
import com.gregtechceu.gtceu.api.recipe.logic.OCParams;
import com.gregtechceu.gtceu.api.recipe.logic.OCResult;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import com.google.common.collect.Table;
import com.gtladd.gtladditions.api.machine.feature.IThreadModifierPart;
import com.gtladd.gtladditions.api.machine.multiblock.GTLAddWorkableElectricMultipleRecipesMachine;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.data.NanochipBlocks;
import com.gtlmodular.common.data.nanochip.NanochipComplexPattern;
import com.gtlmodular.common.data.nanochip.NanochipRecipeTypes;
import com.gtlmodular.common.machine.MultiTypeLookupHost;
import com.gtlmodular.common.machine.engine.IThreadedRecipeMachine;
import com.gtlmodular.common.machine.thread.IThreadHatchPart;
import com.hepdd.gtmthings.api.misc.WirelessEnergyManager;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import it.unimi.dsi.fastutil.longs.LongIterator;
import org.gtlcore.gtlcore.api.machine.multiblock.IModularMachineHost;
import org.gtlcore.gtlcore.api.machine.multiblock.IModularMachineModule;
import org.gtlcore.gtlcore.api.recipe.ingredient.LongIngredient;
import org.gtlcore.gtlcore.utils.NumberUtils;
import org.gtlcore.gtlcore.utils.datastructure.ModuleRenderInfo;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public class NanochipAssemblyComplexMachine extends GTLAddWorkableElectricMultipleRecipesMachine
    implements IDisplayUIMachine,
    IThreadedRecipeMachine,
    IModularMachineHost<NanochipAssemblyComplexMachine>,
    IMachineLife,
    NanochipStructureRefresh.Refreshable,
    MultiTypeLookupHost {

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        NanochipAssemblyComplexMachine.class,
        WorkableMultiblockMachine.MANAGED_FIELD_HOLDER
    );
    public static final boolean NAC_PRECHARGE_WHOLE_RECIPE = true;
    public static final boolean NAC_MULTI_TYPE_RECIPES = true;
    public static final boolean NAC_PATTERN_LOCK_HARD_FIX = true;
    private final NanochipMirrorBindGuard mirrorBindGuard = NanochipMirrorBindGuard.create();
    private volatile long foldTick = Long.MIN_VALUE;
    private volatile boolean foldValue;

    /** 上一次真判定是「成形」，且之后本 tick 内又被折叠过 ⇒ 下一 tick 必须补一次真判定。 */
    private volatile boolean foldDebt;

    private static final long FOLD_NO_TICK = Long.MIN_VALUE;
    private static final long UNFORMED_AUDIT_INTERVAL_TICKS = 300L;
    private ServerPlayer pendingRefreshRequester;
    private long refreshReportAtTick = Long.MAX_VALUE;
    private static final long REFRESH_REPORT_DELAY_TICKS = 40L;
    public static final int DEFAULT_DIRECT_PARALLEL_CAP = 1024;
    public static final int DEFAULT_DIRECT_CROSS_RECIPE_THREADS = 1;
    public static final int MAX_OVERCLOCKS = 2;
    public static final int FULL_MIN_DURATION_TICKS = 100;
    public static final int DIRECT_MIN_DURATION_TICKS = 400;

    /** 单个模块给直通档并行的倍率最多计两次（防止堆模块把直通档顶成全流程档）。 */
    private static final int PARALLEL_STACK_CAP = 2;

    private static final int MODULE_REFRESH_INTERVAL = 20;
    private final NanochipCalibration calibration = new NanochipCalibration();
    private final NanochipVacuumNetwork vacuumNetwork = new NanochipVacuumNetwork();
    private final NanochipPipeGraph pipeGraph = new NanochipPipeGraph();
    private boolean vacuumDirty = true;
    private final Set<IModularMachineModule<NanochipAssemblyComplexMachine, ?>> modules = new LinkedHashSet();
    private final List<BlockPos> lastMatchedModuleSlots = new ArrayList<BlockPos>();
    private volatile List<BlockPos> cachedModuleSlots = List.of();
    private volatile List<BlockPos> restoredModuleSlots = List.of();

    /** 存档快照是否已经"采用或否证"过一次（避免每 20 tick 重验；未加载时<b>不定论</b>）。 */
    private volatile boolean restoredSlotsSettled;

    private long lastRescanTick = -1L;
    private static final int NAC_SLOT_HEARTBEAT_INTERVAL = 20;
    private int nacSlotHeartbeat = -1;
    private int lastNacSlotPartCount = -1;
    public static final int RESYNC_COALESCE_TICKS = 20;
    public static final int JOIN_QUIET_TICKS = 200;
    private final AtomicBoolean resyncRequested = new AtomicBoolean(false);
    private long lastForcedResyncTick = -10000L;
    private long joinQuietUntilTick = -10000L;

    /** 「复合体已成形」正文格式（INFO 与降级后的 debug <b>共用同一条文案</b>，避免两处漂移）。 */
    private static final String FORMED_LINE_FORMAT = "[gtlmodular] \u7eb3\u7c73\u82af\u7247\u7ec4\u88c5\u590d\u5408\u4f53 \u5df2\u6210\u5f62 @{}\uff08\u6863\u4f4d={}\uff0cF \u4f4d\u4e0a\u6210\u5f62\u6a21\u5757={}\uff0c\u5df2\u8fde\u63a5\u6a21\u5757={}/{}\uff0c{}\uff09";

    private static final String INVALID_LINE_FORMAT = "[gtlmodular] \u7eb3\u7c73\u82af\u7247\u7ec4\u88c5\u590d\u5408\u4f53 \u7ed3\u6784\u5931\u6548 @{}\uff08\u7b49\u73a9\u5bb6\u8865\u9f50\u7ed3\u6784\uff1b\u672c\u6b21\u65ad\u5f00\u6a21\u5757 {} \u4e2a\uff09";
    private static final String REMOVAL_INVALIDATE_CONCLUSION = "\u65b9\u5757\u79fb\u9664\u5b9a\u70b9\u5931\u6548";
    private static final String REMOVAL_INVALIDATE_LINE_FORMAT = "[gtlmodular] \u7eb3\u7c73\u82af\u7247\u7ec4\u88c5\u590d\u5408\u4f53 \u65b9\u5757\u79fb\u9664 \u21d2 \u5b9a\u70b9\u91cd\u5224 @{}\uff08\u79fb\u9664\u683c={}\uff1b\u8dd1\u4e0d\u8dd1\u5339\u914d\u3001\u6210\u5f62\u8fd8\u662f\u5931\u6548\u5168\u90e8\u7531 gtlcore \u81ea\u5df1\u5224\uff09";
    public static final int ENERGY_DISTRIBUTE_INTERVAL = 20;
    private long lastEnergyDistributeTick = -1L;
    public static final int UNLIMITED_ASSIST_LOG_INTERVAL = 200;
    private long lastUnlimitedAssistLogTick = Long.MIN_VALUE;
    private TickableSubscription moduleRefreshSub;
    private long lastUiRefreshTick = -1L;
    @DescSynced
    private String syncedMode = "\u76f4\u901a\u6863";
    @DescSynced
    private String syncedCalibrationText = "\u672a\u6821\u51c6";
    @DescSynced
    private String syncedBreakdownText = "";
    @DescSynced
    private String syncedModuleText = "\u672a\u5b89\u88c5\u6a21\u5757";
    @DescSynced
    private long syncedParallelShown = 1L;
    @DescSynced
    private int syncedCalibrationTier;
    @DescSynced
    private int syncedActiveFamilyOrdinal = -1;
    @DescSynced
    private boolean syncedFullWindowDenominator = false;
    @DescSynced
    private String syncedVacuumText = "\u65e0";
    private long lastVacuumTotal = -1L;
    @Persisted
    @DescSynced
    @Nullable
    private UUID gridPowerUser;
    public static final int GRID_USER_LOG_INTERVAL = 200;
    private long lastGridUserLogTick = Long.MIN_VALUE;
    private transient NanochipEnergy.GridEnergyContainer gridEnergyContainer;
    @DescSynced
    private String syncedFamilyCounts = "";

    @DescSynced
    private int syncedThreadHatchThreads = 1;
    @DescSynced
    private String syncedFamilyTiers = "";
    @DescSynced
    private long syncedHistoryTotal;
    @DescSynced
    @Persisted
    private String syncedNacSlots = "";
    public static final int MAX_NAC_SLOTS = 256;
    public static final boolean NAC_INDEPENDENT_THREADS = true;
    private GTRecipeType[] simpleModeRecipeTypes;
    public static final int MAX_CROSS_RECIPE_THREADS = 256;
    public static final int FULL_PARALLEL_CAP = Integer.MAX_VALUE;
    public static final int LEGACY_CROSS_RECIPE_PARALLEL_CAP = 0x7FFFFF;
    public static final boolean NAC_SATURATING_PARALLEL = true;
    public static final boolean NAC_PER_THREAD_FULL_PARALLEL = true;
    private IThreadModifierPart threadPartMachine;
    public static final String LANG_PARALLEL_TOTAL = "gtlmodular.nanochip.parallel.total";
    public static final boolean SHOW_VERBOSE_HOST_LINES = false;
    private static final String KEY_CIRCUIT_CALIBRATION = "circuit-calibration";
    private long lastCraftLogTick = -10000L;
    private long lastHostPrechargeLogTick = -10000L;
    private long lastNoFitLogTick = -10000L;
    public static final boolean CALIBRATION_WHITELIST_ENABLED = true;
    private long lastWhitelistCountLogTick = -10000L;
    private long lastWhitelistMissLogTick = -10000L;
    private long lastCalibrationLogTick = -10000L;
    private int lastLoggedCalibrationTier = -1;
    @DescSynced
    private long syncedModuleDrawPerTick;
    private long drawAccumulator;
    private long drawWindowSecond = Long.MIN_VALUE;
    public static final long ON_DEMAND_POWER_FLOOR_EU = 0x3FFFFFFFFFFFFFFFL;
    private static final int LOADED_PROBE_RADIUS = 32;
    private static final int LOADED_PROBE_STEP = 16;
    private static final boolean LOAD_PARTS_RECOVERY_ENABLED = false;
    private static final long LOAD_PARTS_RECOVERY_WINDOW_TICKS = 40L;
    private static final long LOAD_PARTS_RECOVERY_RETRY_TICKS = 20L;
    private static final boolean LOAD_PARTS_INVALIDATE_RECOVERY_ENABLED = true;
    private static final int LOAD_PARTS_INVALIDATE_MAX_CYCLES = 4;
    private static final int LOAD_PARTS_INVALIDATE_MAX_THROWN = 8;
    private boolean loadPartsRecoveryDone;

    /** 恢复窗口的截止 gameTime；{@code -1} = 还没起算（首帧按当时的 gameTime 起算，避免用 Long.MIN_VALUE 做减法溢出）。 */
    private long loadPartsRecoveryDeadline = -1L;

    private long loadPartsRecoveryNextTry = -1L;
    private int loadPartsRecoveryAttempts;
    private long loadPartsRecoveryLastAttempt = -1L;

    /** 「未就绪判据分量」诊断行的最小间隔（tick）；{@value} = 10 秒（比状态汇报的 2 秒慢得多，避免刷屏）。 */
    private static final long LOAD_PARTS_RECOVERY_DIAG_INTERVAL_TICKS = 200L;

    private static final int LOAD_PARTS_RECOVERY_DIAG_BUDGET = 6;
    private long loadPartsInvalidateLastTick = -1L;
    private int loadPartsInvalidateCount;
    private boolean invalidateStructurePending;
    private int loadPartsInvalidateIneffective;
    private boolean loadPartsInvalidateGaveUp;
    private int loadPartsInvalidateThrown;
    private long loadPartsRecoveryThrowLastLog = -1L;
    private boolean structureCellsCrossChecked;
    public static final boolean NAC_MODULE_SCAN_ROTATE_BY_HOST = NanochipModuleLinkHost.NAC_MODULE_SCAN_ROTATE_BY_HOST;

    private static final long INVALID_GRACE_TICKS = 100L;
    private long moduleDisconnectDeadline = -1L;
    private static final String NBT_MODULE_SLOTS = "GTLModularNacModuleSlots";

    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    public void asyncCheckPattern(long periodID) {
        super.asyncCheckPattern(periodID);
        if (!this.isFormed()) {}
    }

    public boolean checkPatternWithTryLock() {
        return super.checkPatternWithTryLock();
    }

    public boolean checkPatternWithLock() {
        return super.checkPatternWithLock();
    }

    private void confirmFoldedPattern() {
        if (!this.foldDebt) {
            return;
        }
        Level level = this.getLevel();
        if (level == null || level.isClientSide || !this.isFormed()) {
            this.foldDebt = false;
            return;
        }
        MultiblockState state = this.getMultiblockState();
        if (state == null) {
            this.foldDebt = false;
            return;
        }
        if (!this.getPatternLock().tryLock()) {
            return;
        }
        try {
            if (state.cache == null) {
                this.foldDebt = false;
                return;
            }
            LongIterator cacheIterator = state.cache.longIterator();
            while (cacheIterator.hasNext()) {
                BlockState bs;
                BlockPos pos = BlockPos.of((long) cacheIterator.nextLong());
                if (
                    pos.equals((Object) this.getPos()) ||
                        (bs = level.getBlockState(pos)).getBlock() instanceof ActiveBlock ||
                        level.getBlockEntity(pos) instanceof IMachineBlockEntity
                ) continue;
                this.foldDebt = false;
                state.onBlockStateChanged(pos, bs);
                return;
            }
        } finally {
            this.getPatternLock().unlock();
        }
        this.foldDebt = false;
    }

    @Override
    public void requestStructureRefresh(ServerPlayer requester) {
        this.pendingRefreshRequester = requester;
        Level level = this.getLevel();
        if (level instanceof ServerLevel) {
            ServerLevel serverLevel = (ServerLevel) level;
            MultiblockWorldSavedData.getOrCreate((ServerLevel) serverLevel)
                .addAsyncLogic((IMultiController) this);
        }
        Level lv = this.getLevel();
        long l = this.refreshReportAtTick = lv == null ? Long.MAX_VALUE : lv.getGameTime() + 40L;
        if (this.isFormed() && !this.getMultiblockState().hasError() && this.hasRegisteredParts()) {
            this.reportRefreshResult();
            return;
        }
        if (requester != null) {
            requester.sendSystemMessage(
                (Component) Component.translatable(
                    (String) "gtlmodular.nanochip.structure.refresh.requested"
                )
                    .withStyle(ChatFormatting.YELLOW)
            );
        }
    }

    private void reportRefreshResult() {
        List<String> audit;
        ServerPlayer requester = this.pendingRefreshRequester;
        if (requester == null) {
            return;
        }
        this.pendingRefreshRequester = null;
        this.refreshReportAtTick = Long.MAX_VALUE;
        if (this.isFormed()) {
            requester.sendSystemMessage(
                (Component) Component.translatable(
                    (String) "gtlmodular.nanochip.structure.refresh.ok"
                )
                    .withStyle(ChatFormatting.GREEN)
            );
            return;
        }
        requester.sendSystemMessage(
            (Component) Component.translatable(
                (String) "gtlmodular.nanochip.structure.refresh.fail"
            )
                .withStyle(ChatFormatting.RED)
        );
        Level lv = this.getLevel();
        List<String> list = audit = lv == null ? List.of() :
            NanochipComplexPattern.auditStructure(lv, this.getPos(), 8);
        if (audit.isEmpty()) {
            requester.sendSystemMessage(
                (Component) Component.translatable(
                    (String) "gtlmodular.nanochip.structure.refresh.other"
                )
                    .withStyle(ChatFormatting.GRAY)
            );
        } else {
            for (String line : audit) {
                requester.sendSystemMessage(
                    (Component) Component.literal((String) ("\u00a7c\u00b7 \u00a77" + line))
                );
            }
        }
    }

    /** 客户端只读：本机取电身份（{@code null} = 没登记放置者 ⇒ 走"必须有能源仓"的老行为）。 */
    public UUID gridPowerUser() {
        return this.gridPowerUser;
    }

    private NanochipEnergy.GridEnergyContainer gridEnergyContainer() {
        if (this.gridEnergyContainer == null) {
            this.gridEnergyContainer = new NanochipEnergy.GridEnergyContainer(this);
        }
        return this.gridEnergyContainer;
    }

    public boolean hasGridPowerIdentity() {
        return NanochipEnergy.hasGridPowerIdentity(this);
    }

    public void onMachinePlaced(@Nullable LivingEntity player, ItemStack stack) {
        if (player instanceof Player) {
            Player p = (Player) player;
            this.gridPowerUser = p.getUUID();
        }
    }

    @Nullable
    UUID resolveGridUser() {
        if (this.gridPowerUser != null) {
            return this.gridPowerUser;
        }
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide || !GTLModularConfig.isNanochipGridPowerEnabled()) {
            return null;
        }
        this.gridPowerUser = UUID.randomUUID();
        this.markDirty();

        return this.gridPowerUser;
    }

    public EnergyContainerList getEnergyContainer() {
        EnergyContainerList own = super.getEnergyContainer();
        if (!GTLModularConfig.isNanochipGridPowerEnabled() && !GTLModularConfig.isNanochipFreeEnergyEnabled()) {
            return own;
        }
        ArrayList<IEnergyContainer> list = new ArrayList<IEnergyContainer>();
        list.add(this.gridEnergyContainer());
        if (own != null) {
            for (IEnergyContainer c : NanochipEnergy.innerContainers(own)) {
                if (c == null || c == this.gridEnergyContainer()) continue;
                list.add(c);
            }
        }
        return new EnergyContainerList(list);
    }

    void warnGridDrawWithoutUser(String site) {
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide) {
            return;
        }
        long now = lv.getGameTime();
        if (this.lastGridUserLogTick != Long.MIN_VALUE && now - this.lastGridUserLogTick < 200L) {
            return;
        }
        this.lastGridUserLogTick = now;
        GTLModular.LOGGER.warn(
            "[gtlmodular] NAC @{} \u7535\u7f51\u53d6\u7535\u4e0d\u53ef\u7528\uff08{}\uff09\uff1a\u672c\u673a\u6ca1\u6709\u8bb0\u5f55\u5230\u653e\u7f6e\u8005 UUID\uff08\u65e7\u5b58\u6863\u8bfb\u6863 / \u975e\u73a9\u5bb6\u653e\u7f6e\uff09\u3002\u2605 \u672c\u673a\u5df2\u81ea\u52a8\u9000\u56de\u3010\u5fc5\u987b\u6709\u80fd\u6e90\u4ed3\u3011\u7684\u8001\u884c\u4e3a\uff0c\u4e0d\u4f1a\u9759\u9ed8\u4e0d\u53d6\u7535\u3002\u6062\u590d\u529e\u6cd5\uff1a\u62c6\u653e\u4e00\u6b21\u63a7\u5236\u5668\u628a\u653e\u7f6e\u8005\u91cd\u65b0\u767b\u8bb0\uff0c\u5e76\u786e\u8ba4 config \u91cc nanochipComplex.gridPower.enabled = true\u3002\uff08\u6ca1\u6709\u80fd\u6e90\u4ed3\u7684\u673a\u5668\u5728\u6062\u590d\u524d\u4f1a\u539f\u5730\u7b49\u7535\uff0c\u4e0d\u9000\u8fdb\u5ea6\u3001\u4e0d\u6389\u6599\uff09",
            (Object) this.getPos(),
            (Object) site
        );
    }

    private void registerGridPowerHandler() {
        if (!GTLModularConfig.isNanochipGridPowerEnabled() && !GTLModularConfig.isNanochipFreeEnergyEnabled()) {
            return;
        }
        NanochipEnergy.GridEnergyContainer grid = this.gridEnergyContainer();
        try {
            Table proxy = this.getCapabilitiesProxy();
            if (proxy == null) {
                return;
            }
            IO io = IO.IN;
            EURecipeCapability cap = EURecipeCapability.CAP;
            List existing = (List) proxy.get((Object) io, (Object) cap);
            List writable = existing == null ? new ArrayList() :
                (existing instanceof ArrayList ? existing : new ArrayList(existing));
            if (writable.contains(grid)) {
                return;
            }
            writable.add(grid);
            proxy.put((Object) io, (Object) cap, writable);

        } catch (Throwable t) {
            this.warnGridDrawWithoutUser(
                "\u7535\u7f51\u5904\u7406\u5668\u6ce8\u518c\u5931\u8d25\uff1a" + t.getClass().getSimpleName()
            );
        }
    }

    private void unregisterGridPowerHandler() {
        try {
            Table proxy = this.getCapabilitiesProxy();
            if (proxy == null) {
                return;
            }
            EURecipeCapability cap = EURecipeCapability.CAP;
            IO io = IO.IN;
            List existing = (List) proxy.get((Object) io, (Object) cap);
            NanochipEnergy.GridEnergyContainer grid = this.gridEnergyContainer();
            if (existing == null || !existing.contains(grid)) {
                return;
            }
            List writable = existing instanceof ArrayList ? existing : new ArrayList(existing);
            writable.remove(grid);
            if (writable.isEmpty()) {
                proxy.remove((Object) io, (Object) cap);
            } else {
                proxy.put((Object) io, (Object) cap, (Object) writable);
            }
        } catch (Throwable throwable) {}
    }

    public String nacSlotsEncoded() {
        return this.syncedNacSlots;
    }

    private void publishNacSlots() {
        Level level = this.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        String encoded = this.encodeNacSlots();
        if (!encoded.equals(this.syncedNacSlots)) {
            this.syncedNacSlots = encoded;
        }
    }

    private void clearNacSlots() {
        Level level = this.getLevel();
        if (level != null && level.isClientSide) {
            return;
        }
        if (!this.syncedNacSlots.isEmpty()) {
            this.syncedNacSlots = "";
        }
    }

    private boolean tickNacSlotHeartbeat() {
        int parts;
        Level level = this.getLevel();
        if (level == null || level.isClientSide) {
            return false;
        }
        if (++this.nacSlotHeartbeat % 20 != 0) {
            return false;
        }
        if (!this.isFormed()) {
            return false;
        }
        int n = parts = this.getParts() == null ? 0 : this.getParts().size();
        if (parts == this.lastNacSlotPartCount) {
            return false;
        }
        int previous = this.lastNacSlotPartCount;
        this.lastNacSlotPartCount = parts;
        this.publishNacSlots();

        return true;
    }

    private String encodeNacSlots() {
        List parts = this.getParts();
        StringBuilder sb = new StringBuilder();
        int kept = 0;
        int dropped = 0;
        for (IMultiPart part : (List<IMultiPart>) parts) {
            if (part == null || part.self() == null) continue;
            if (kept >= 256) {
                ++dropped;
                continue;
            }
            if (kept > 0) {
                sb.append(',');
            }
            sb.append(part.self().getPos().toShortString());
            ++kept;
        }
        if (dropped > 0) {}

        return sb.toString();
    }

    public int syncedCountOf(int ordinal) {
        if (this.syncedFamilyCounts == null || this.syncedFamilyCounts.isEmpty()) {
            return 0;
        }
        String[] parts = this.syncedFamilyCounts.split(",");
        if (ordinal < 0 || ordinal >= parts.length) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[ordinal].trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public int syncedTierOf(int ordinal) {
        if (this.syncedFamilyTiers == null || this.syncedFamilyTiers.isEmpty()) {
            return 0;
        }
        String[] parts = this.syncedFamilyTiers.split(",");
        if (ordinal < 0 || ordinal >= parts.length) {
            return 0;
        }
        try {
            return Integer.parseInt(parts[ordinal].trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public double syncedShareOf(int ordinal) {
        double den = NanochipCalibration.denominatorFor(
            this.syncedHistoryTotal, this.syncedFullWindowDenominator
        );
        if (den <= 0.0) {
            return 0.0;
        }
        return Math.min(1.0, (double) this.syncedCountOf(ordinal) / den);
    }

    public boolean syncedUsesFullWindowDenominator() {
        return this.syncedFullWindowDenominator;
    }

    public double syncedHistoryProgress() {
        return Math.min(1.0, (double) this.syncedHistoryTotal / 100000.0);
    }

    public long syncedHistoryTotal() {
        return this.syncedHistoryTotal;
    }

    public int syncedActiveFamilyOrdinal() {
        return this.syncedActiveFamilyOrdinal;
    }

    public double syncedCalibrationDenominator() {
        return NanochipCalibration.denominatorFor(
            this.syncedHistoryTotal, this.syncedFullWindowDenominator
        );
    }

    public long syncedFamilyCount(int ordinal) {
        return this.syncedCountOf(ordinal);
    }

    public NanochipAssemblyComplexMachine(IMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }

    public RecipeLogic createRecipeLogic(Object... args) {
        return new NACThreadedRecipeLogic(this);
    }

    public GTRecipeType[] getRecipeTypes() {
        if (!GTLModularConfig.isNanochipSimpleLogistics()) {
            return super.getRecipeTypes();
        }
        if (this.simpleModeRecipeTypes == null) {
            GTRecipeType[] base = super.getRecipeTypes();
            GTRecipeType[] extra = new GTRecipeType[base.length + 1];
            System.arraycopy(base, 0, extra, 0, base.length);
            extra[base.length] = NanochipRecipeTypes.CONVERSION;
            this.simpleModeRecipeTypes = extra;
        }
        return this.simpleModeRecipeTypes;
    }

    public GTRecipeType getRecipeType() {
        GTRecipeType[] types = this.getRecipeTypes();
        if (types.length == 0) {
            return null;
        }
        int idx = this.getActiveRecipeType();
        if (idx < 0) {
            idx = 0;
        } else if (idx >= types.length) {
            idx = types.length - 1;
        }
        return types[idx];
    }

    @Override
    public boolean searchesAllRecipeTypes() {
        return true;
    }

    @Override
    public int baseThreads() {
        return this.getMultipleThreads();
    }

    @Override
    public int parallelMultiplier() {
        return Math.max(1, this.getMaxParallel());
    }

    @Override
    public boolean usesParallelHatch() {
        return false;
    }

    private int countThreadHatchThreads() {
        long total = 0L;
        for (IMultiPart part : this.getParts()) {
            IThreadHatchPart hatch;
            if (
                !(part instanceof IThreadHatchPart) ||
                    (total += (long) Math.max(0, (hatch = (IThreadHatchPart) part).getThreads())) < Integer.MAX_VALUE
            ) continue;
            return Integer.MAX_VALUE;
        }
        return (int) total;
    }

    public boolean isActive() {
        return this.isFormed() && this.isWorkingEnabled();
    }

    public boolean fullMode() {
        for (IModularMachineModule m : this.getModules()) {
            NanochipModuleMachine module;
            if (
                !(m instanceof NanochipModuleMachine) || !(module = (NanochipModuleMachine) m).isFormed() ||
                    module.getModuleKind() != NanochipModuleKind.ASSEMBLY_MATRIX
            ) continue;
            return true;
        }
        return false;
    }

    public int minDurationTicks() {
        return this.fullMode() ? 100 : 400;
    }

    public int directParallelCap() {
        return Math.max(1, GTLModularConfig.getNanochipDirectParallelCap());
    }

    public int directThreads() {
        return Math.max(1, Math.min(16, GTLModularConfig.getNanochipDirectCrossRecipeThreads()));
    }

    public int baseCrossRecipeThreads() {
        if (!this.isFormed()) {
            return 1;
        }
        if (!this.fullMode()) {
            return this.directThreads();
        }
        long threads = 2L << Math.min(30, Math.max(0, this.getTier() - 1));
        return (int) Math.min(256L, threads);
    }

    public int getMultipleThreads() {
        if (this.getLevel() != null && this.getLevel().isClientSide) {
            return Math.max(1, this.syncedThreadHatchThreads);
        }
        int hatch = this.countThreadHatchThreads();
        if (hatch > 0) {
            return Math.max(1, Math.min(256, hatch));
        }
        return 1;
    }

    public int effectiveExtraThreads() {
        return Math.max(0, this.getMultipleThreads() - this.baseCrossRecipeThreads());
    }

    public boolean hasCrossRecipeThreads() {
        return this.isFormed() && this.getMultipleThreads() > 1;
    }

    public IThreadModifierPart getThreadPartMachine() {
        return this.threadPartMachine;
    }

    public void setThreadPartMachine(IThreadModifierPart part) {
        this.threadPartMachine = part;
    }

    private void clearThreadPart() {
        this.threadPartMachine = null;
    }

    public int getMaxParallel() {
        if (!this.isFormed()) {
            return 1;
        }
        if (this.fullMode()) {
            return Integer.MAX_VALUE;
        }
        long parallel = this.directParallelCap();
        for (NanochipModuleKind kind : NanochipModuleKind.values()) {
            int count = Math.min(2, this.countModules(kind));
            for (int i = 0; i < count; ++i) {
                parallel = NanochipAssemblyComplexMachine.saturatingMul(
                    parallel, (long) kind.parallelFactor()
                );
            }
        }
        return Math.max(1, NanochipAssemblyComplexMachine.saturatingToInt(parallel));
    }

    protected void addParallelDisplay(List<Component> textList) {
        if (textList == null) {
            return;
        }
        super.addParallelDisplay(textList);
        NanochipStateSync.addParallelDisplay(this, textList);
    }

    public int countModules(NanochipModuleKind kind) {
        return NanochipModuleLinkHost.countModules(this, kind);
    }

    public int formedModuleCount() {
        return NanochipModuleLinkHost.formedModuleCount(this);
    }

    public double moduleEuMultiplier(NanochipCalibration.Family family) {
        double mul = 1.0;
        for (IModularMachineModule m : this.getModules()) {
            NanochipModuleKind kind;
            NanochipModuleMachine module;
            if (
                !(m instanceof NanochipModuleMachine) || !(module = (NanochipModuleMachine) m).isFormed() ||
                    !(kind = module.getModuleKind()).appliesTo(family) || kind.euFactor() >= 1.0
            ) continue;
            double factor = kind.euFactor();
            if (kind.isWaterScaledOrganizer()) {
                double strength = module.waterStrength();
                if (strength <= 0.0) continue;
                NanochipCalibration.Family waterFamily = kind.organizerFamily();
                if (waterFamily != null && this.calibration.specialActive(waterFamily)) {
                    strength *= 2.0;
                }
                factor = Math.pow(factor, Math.min(4.0, strength));
            } else if (kind == NanochipModuleKind.BOARD_PROCESSOR) {
                factor *= module.impurityEuMultiplier();
            }
            mul *= factor;
        }
        return Math.max(0.1, Math.min(10.0, mul));
    }

    public double moduleDurationMultiplier(NanochipCalibration.Family family) {
        double mul = 1.0;
        for (IModularMachineModule m : this.getModules()) {
            NanochipModuleKind kind;
            NanochipModuleMachine module;
            if (
                !(m instanceof NanochipModuleMachine) || !(module = (NanochipModuleMachine) m).isFormed() ||
                    !(kind = module.getModuleKind()).appliesTo(family) || kind.durationFactor() >= 1.0
            ) continue;
            double factor = kind.durationFactor();
            if (kind.isWaterScaledOrganizer()) {
                double strength = module.waterStrength();
                if (strength <= 0.0) continue;
                NanochipCalibration.Family waterFamily = kind.organizerFamily();
                if (waterFamily != null && this.calibration.specialActive(waterFamily)) {
                    strength *= 2.0;
                }
                factor = Math.pow(factor, Math.min(4.0, strength));
            }
            mul *= factor;
        }
        return Math.max(0.05, mul);
    }

    public static GTRecipe nacRecipeModifier(
        MetaMachine machine, GTRecipe recipe, OCParams params, OCResult result
    ) {
        if (!(machine instanceof NanochipAssemblyComplexMachine)) {
            return null;
        }
        NanochipAssemblyComplexMachine nac = (NanochipAssemblyComplexMachine) machine;
        return nac.buildRecipe(recipe);
    }

    public GTRecipe buildRecipe(GTRecipe recipe) {
        int overclocks;
        long maxVoltage = this.getOverclockVoltage();
        if (maxVoltage <= 0L) {
            return null;
        }
        GTRecipe copy = recipe.copy();
        long eut = Math.max(1L, RecipeHelper.getInputEUt((GTRecipe) copy));
        int duration = Math.max(1, copy.duration);
        int floorTicks = this.minDurationTicks();
        for (overclocks = 0; overclocks < 2 && eut <= maxVoltage / 4L && duration / 2 >= floorTicks; ++overclocks) {
            eut *= 4L;
            duration /= 2;
        }
        NanochipCalibration.Family family = NanochipAssemblyComplexMachine.familyOf(recipe);
        double euMul = this.calibration.euMultiplier() * this.moduleEuMultiplier(family);
        double durMul = this.calibration.durationMultiplier(family) * this.moduleDurationMultiplier(family);
        long newEut = (long) Math.max(1.0, Math.min(9.223372036854776E18, (double) eut * euMul));
        int newDuration = (int) Math.max(
            (long) floorTicks,
            Math.min(
                Integer.MAX_VALUE, Math.round((double) duration * durMul)
            )
        );
        RecipeHelper.setInputEUt((GTRecipe) copy, (long) newEut);
        copy.duration = newDuration;
        copy.ocTier = overclocks;
        return copy;
    }

    public static NanochipCalibration.Family familyOf(GTRecipe recipe) {
        if (recipe == null) {
            return NanochipCalibration.Family.PRIMITIVE;
        }
        NanochipCalibration.Family fromData = NanochipAssemblyComplexMachine.calibrationFamilyFromData(recipe);
        if (fromData != null) {
            return fromData;
        }
        try {
            List outs = recipe.getOutputContents((RecipeCapability) ItemRecipeCapability.CAP);
            for (Content c : (List<Content>) outs) {
                ItemStack stack = NanochipAssemblyComplexMachine.firstItemStackOf(c.content);
                if (stack == null || stack.isEmpty()) continue;
                return NanochipCalibration.Family.of(stack);
            }
        } catch (RuntimeException runtimeException) {}
        return NanochipCalibration.Family.PRIMITIVE;
    }

    private static NanochipCalibration.Family calibrationFamilyFromData(GTRecipe recipe) {
        if (recipe.data == null) {
            return null;
        }
        if (!recipe.data.contains(KEY_CIRCUIT_CALIBRATION)) {
            return null;
        }
        String raw = recipe.data.getString(KEY_CIRCUIT_CALIBRATION);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String name = raw.trim().toUpperCase(Locale.ROOT);
        if ("BIO".equals(name)) {
            name = "BIOWARE";
        }
        try {
            return NanochipCalibration.Family.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static ItemStack firstItemStackOf(Object content) {
        if (content instanceof ItemStack) {
            ItemStack stack = (ItemStack) content;
            return stack.isEmpty() ? null : stack;
        }
        if (content instanceof ItemStack[]) {
            ItemStack[] stacks;
            for (ItemStack stack : stacks = (ItemStack[]) content) {
                if (stack == null || stack.isEmpty()) continue;
                return stack;
            }
            return null;
        }
        if (content instanceof Ingredient) {
            Ingredient ingredient = (Ingredient) content;
            try {
                ItemStack[] stacks = ingredient.getItems();
                if (stacks != null) {
                    for (ItemStack stack : stacks) {
                        if (stack == null || stack.isEmpty()) continue;
                        return stack;
                    }
                }
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    static long producedCountOf(Object content) {
        if (content instanceof LongIngredient) {
            LongIngredient longIngredient = (LongIngredient) ((Object) content);
            return longIngredient.getActualAmount();
        }
        if (content instanceof SizedIngredient) {
            SizedIngredient sized = (SizedIngredient) content;
            return sized.getAmount();
        }
        ItemStack stack = NanochipAssemblyComplexMachine.firstItemStackOf(content);
        return stack == null ? 1L : Math.max(1L, (long) stack.getCount());
    }

    void logCraftedRecipe(GTRecipe recipe) {
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide || recipe == null) {
            return;
        }
        long now = lv.getGameTime();
        if (now - this.lastCraftLogTick < 20L) {
            return;
        }
        this.lastCraftLogTick = now;
        GTRecipeType activeType = this.getRecipeType();
    }

    void noteNoFit(long budget, int candidates) {
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide) {
            return;
        }
        long now = lv.getGameTime();
        if (now - this.lastNoFitLogTick < 20L) {
            return;
        }
        this.lastNoFitLogTick = now;
        Object limitText = budget == Long.MAX_VALUE ?
            "\u6bcf\u6761\u914d\u65b9\u5404\u81ea\u6ee1\u5e76\u884c \u00b7 \u53bb\u603b\u6c60\u540e\u4e0a\u9650 Long.MAX_VALUE" :
            "\u5e76\u884c\u603b\u6c60 " + budget;
    }

    void noteHostPrechargeWaiting(long need, long stored) {
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide) {
            return;
        }
        long now = lv.getGameTime();
        if (now - this.lastHostPrechargeLogTick < 20L) {
            return;
        }
        this.lastHostPrechargeLogTick = now;
    }

    private static NanochipCalibration.Family familyForAccounting(GTRecipe recipe) {
        if (recipe != null) {
            try {
                if (recipe.getType() == NanochipRecipeTypes.CONVERSION) {
                    List outs = recipe.getOutputContents((RecipeCapability) ItemRecipeCapability.CAP);
                    for (Content c : (List<Content>) outs) {
                        ResourceLocation realId;
                        ItemStack real;
                        ItemStack produced = NanochipAssemblyComplexMachine.firstItemStackOf(c.content);
                        if (
                            produced == null || produced.isEmpty() || !NanochipConversionMap.isCc(produced) ||
                                (real = NanochipConversionMap.materialize(produced)) == null || real.isEmpty() ||
                                (realId = BuiltInRegistries.ITEM.getKey(real.getItem())) == null
                        )
                            continue;
                        return NanochipCalibration.Family.of(realId);
                    }
                }
            } catch (RuntimeException runtimeException) {}
        }
        return NanochipAssemblyComplexMachine.familyOf(recipe);
    }

    private void recordProduction(GTRecipe recipe) {
        ResourceLocation whitelistRecipeId;
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide || recipe == null) {
            return;
        }
        if (this.lastWhitelistCountLogTick < 0L) {
            this.lastWhitelistCountLogTick = 0L;
        }
        if ((whitelistRecipeId = recipe.getId()) == null) {
            long now = lv.getGameTime();
            if (now - this.lastWhitelistMissLogTick >= 20L) {
                this.lastWhitelistMissLogTick = now;
            }
            return;
        }
        if (
            !NanochipCalibration.whitelistMatches(
                whitelistRecipeId, GTLModularConfig.getNanochipCalibrationRecipeWhitelist()
            )
        ) {
            long now = lv.getGameTime();
            if (now - this.lastWhitelistMissLogTick >= 20L) {
                this.lastWhitelistMissLogTick = now;
            }
            return;
        }
        List outs = recipe.getOutputContents((RecipeCapability) ItemRecipeCapability.CAP);
        if (outs.isEmpty()) {
            return;
        }
        int unresolved = 0;
        for (Content c : (List<Content>) outs) {
            ItemStack stack = NanochipAssemblyComplexMachine.firstItemStackOf(c.content);
            if (stack == null || stack.isEmpty()) {
                ++unresolved;
                continue;
            }
            NanochipCalibration.Family family = NanochipAssemblyComplexMachine.familyForAccounting(recipe);
            int amount = NanochipAssemblyComplexMachine.saturatingToInt(
                Math.max(
                    1L, NanochipAssemblyComplexMachine.producedCountOf(c.content)
                )
            );
            this.calibration.record(family, amount);
            this.logCalibrationRecord(family, amount);
        }
        if (unresolved > 0) {}

        this.updateSyncedTexts();
    }

    private void logCalibrationRecord(NanochipCalibration.Family family, int amount) {
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide) {
            return;
        }
        int tier = this.calibration.activeTier();
        boolean tierChanged = tier != this.lastLoggedCalibrationTier;
        long now = lv.getGameTime();
        if (!tierChanged && now - this.lastCalibrationLogTick < 20L) {
            return;
        }
        this.lastCalibrationLogTick = now;
        this.lastLoggedCalibrationTier = tier;
        double den = this.calibration.denominator();
    }

    public void recordExternalProduction(GTRecipe recipe) {
        this.recordProduction(recipe);
    }

    /** 每 tick 把档位/校准/模块摘要同步到客户端（供界面文字使用）。 */
    private void tickSync() {
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide) {
            return;
        }
        this.tickDrawWindow();
        this.updateSyncedTexts();
        if (!this.isFormed()) {
            if (this.moduleDisconnectDeadline >= 0L && lv.getGameTime() >= this.moduleDisconnectDeadline) {
                this.moduleDisconnectDeadline = -1L;
                int dropped = this.modules.size();
                this.safeClearModules();
            }
        } else if (this.moduleDisconnectDeadline >= 0L) {
            this.moduleDisconnectDeadline = -1L;
        }
        if (this.pendingRefreshRequester != null && lv.getGameTime() >= this.refreshReportAtTick) {
            this.reportRefreshResult();
        }
    }

    void nanochipTickSync() {
        this.tickSync();
    }

    private void updateSyncedTexts() {
        this.syncedMode = this.fullMode() ? "\u5168\u6d41\u7a0b\u6863" : "\u76f4\u901a\u6863";
        this.syncedCalibrationText = this.calibration.summary();
        this.syncedCalibrationTier = this.calibration.activeTier();
        NanochipCalibration.Family activeFamily = this.calibration.activeFamily();
        this.syncedActiveFamilyOrdinal = activeFamily == null ? -1 : activeFamily.ordinal();
        this.syncedFullWindowDenominator = NanochipCalibration.useFullWindowDenominator();
        this.syncedBreakdownText = this.calibration.breakdown();
        this.syncedFamilyCounts = NanochipStateSync.familyCountsCsv(this);
        this.syncedFamilyTiers = NanochipStateSync.familyTiersCsv(this);
        this.syncedHistoryTotal = this.calibration.total();
        long vacuumTotal = this.vacuumNetwork.total();
        if (this.vacuumDirty || vacuumTotal != this.lastVacuumTotal) {
            this.vacuumDirty = false;
            this.lastVacuumTotal = vacuumTotal;
            this.syncedVacuumText = this.vacuumNetwork.summaryAll();
        }
        this.syncedParallelShown = this.getMaxParallel();
        this.syncedModuleText = NanochipStateSync.moduleText(this);
    }

    public NanochipCalibration getCalibration() {
        return this.calibration;
    }

    public double calibrationEuMultiplierForDisplay() {
        return this.isFormed() ? this.calibration.euMultiplier() : 1.0;
    }

    public double calibrationDurationMultiplierForDisplay() {
        if (!this.isFormed()) {
            return 1.0;
        }
        NanochipCalibration.Family active = this.calibration.activeFamily();
        return active == null ? 1.0 : this.calibration.durationMultiplier(active);
    }

    public int clearCalibration() {
        if (this.getLevel() != null && this.getLevel().isClientSide) {
            return 0;
        }
        int before = this.calibration.clear();
        this.updateSyncedTexts();

        return before;
    }

    public NanochipVacuumNetwork vacuumNetwork() {
        return this.vacuumNetwork;
    }

    public NanochipPipeGraph pipeGraph() {
        return this.pipeGraph;
    }

    public static String routingModeText() {
        return GTLModularConfig.isVacuumRequiresPipes() ?
            "\u00a7e\u7ba1\u9053\u5b9a\u5411\u00a77\uff1a\u5fc5\u987b\u6709\u540c\u8272\u7ba1\u9053\u901a\u8def\u624d\u4f20\u8f93\uff0c\u7167\u539f\u7248" :
            "\u00a7a\u7b80\u5355\u00a77\uff1a\u989c\u8272\u5373\u7ebf\uff0c\u4e0d\u7528\u94fa\u7ba1\u9053";
    }

    private void reconcileRoutingMode() {
        if (GTLModularConfig.isVacuumRequiresPipes()) {
            return;
        }
        int moved = this.vacuumNetwork.flattenAll();
        if (moved > 0) {

            this.markVacuumDirty();
        }
    }

    public void markVacuumDirty() {
        this.vacuumDirty = true;
    }

    public long getModuleDrawPerTick() {
        return this.syncedModuleDrawPerTick;
    }

    private void tickDrawWindow() {
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide) {
            return;
        }
        long second = lv.getGameTime() / 20L;
        if (second != this.drawWindowSecond) {
            if (this.drawWindowSecond != Long.MIN_VALUE) {
                this.syncedModuleDrawPerTick = this.drawAccumulator / 20L;
            }
            this.drawAccumulator = 0L;
            this.drawWindowSecond = second;
        }
    }

    public long getTotalStoredEU() {
        return NanochipEnergy.getTotalStoredEU(this);
    }

    public int wirelessTier() {
        if (!GTLModularConfig.isNanochipGridPowerEnabled() && !GTLModularConfig.isNanochipFreeEnergyEnabled()) {
            return this.tier;
        }
        if (GTLModularConfig.isNanochipFreeEnergyEnabled()) {
            return GTValues.MAX_TRUE;
        }
        UUID u = this.resolveGridUser();
        if (u == null) {
            return this.tier;
        }
        BigInteger bal;
        try {
            bal = WirelessEnergyManager.getUserEU(u);
        } catch (Throwable t) {
            return this.tier;
        }
        long longEu = bal == null || bal.signum() <= 0 ? 0L :
            (bal.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0 ? Long.MAX_VALUE : bal.longValue());
        return longEu == Long.MAX_VALUE ? GTValues.MAX_TRUE : NumberUtils.getFakeVoltageTier(longEu);
    }

    public void refreshWirelessTier() {
        if (!GTLModularConfig.isNanochipGridPowerEnabled() && !GTLModularConfig.isNanochipFreeEnergyEnabled()) {
            return;
        }
        this.tier = this.wirelessTier();
    }

    public long getTotalCapacityEU() {
        return NanochipEnergy.getTotalCapacityEU(this);
    }

    public long getMaxInputVoltage() {
        return NanochipEnergy.getMaxInputVoltage(this);
    }

    public long getMaxInputPower() {
        return NanochipEnergy.getMaxInputPower(this);
    }

    static long saturatingMul(long a, long b) {
        if (a <= 0L || b <= 0L) {
            return 0L;
        }
        return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
    }

    private static long saturatingAdd(long a, long b) {
        if (a <= 0L) {
            return Math.max(0L, b);
        }
        if (b <= 0L) {
            return a;
        }
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }

    private static int saturatingToInt(long v) {
        return v >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.max(0L, v);
    }

    public boolean isEnergySourceEffectivelyUnlimited() {
        return NanochipEnergy.isEnergySourceEffectivelyUnlimited(this);
    }

    public long getObtainableEnergyEU() {
        return NanochipEnergy.getObtainableEnergyEU(this);
    }

    public void logUnlimitedEnergyAssist(String site, long need, long stored) {
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide) {
            return;
        }
        long now = lv.getGameTime();
        if (this.lastUnlimitedAssistLogTick != Long.MIN_VALUE && now - this.lastUnlimitedAssistLogTick < 200L) {
            return;
        }
        this.lastUnlimitedAssistLogTick = now;
        EnergyContainerList e = this.getEnergyContainer();
    }

    public boolean requestModuleEnergy(long amount, boolean lowPriority) {
        if (amount <= 0L) {
            return true;
        }
        Level lv = this.getLevel();
        if (lv == null || lv.isClientSide || !this.isFormed() || !this.isWorkingEnabled()) {
            return false;
        }
        if (lowPriority && this.highPriorityStarved()) {
            return false;
        }
        EnergyContainerList e = this.getEnergyContainer();
        if (e == null || e.getEnergyStored() < amount) {
            return false;
        }
        e.changeEnergy(-amount);
        this.drawAccumulator = NanochipAssemblyComplexMachine.saturatingAdd(this.drawAccumulator, amount);
        return true;
    }

    private boolean highPriorityStarved() {
        for (IModularMachineModule m : this.getModules()) {
            RecipeLogic logic;
            NanochipModuleMachine module;
            if (
                !(m instanceof NanochipModuleMachine) || !(module = (NanochipModuleMachine) m).isFormed() ||
                    module.getModuleKind() == NanochipModuleKind.ASSEMBLY_MATRIX ||
                    (logic = module.getRecipeLogic()) == null || !logic.isWaiting()
            ) continue;
            return true;
        }
        return false;
    }

    private void refreshModulesFromStructure() {
        Level level = this.getLevel();
        if (!(level instanceof ServerLevel) || !this.isFormed()) {
            return;
        }
        List<BlockPos> slots = this.cachedModuleSlots;
        if (slots.isEmpty()) {
            slots = this.adoptRestoredModuleSlots(level);
        }
        if (slots.isEmpty()) {
            return;
        }
        LinkedHashSet<IModularMachineModule> recomputed = new LinkedHashSet<IModularMachineModule>();
        for (BlockPos pos : slots) {
            MetaMachine metaMachine = MetaMachine.getMachine((BlockGetter) level, (BlockPos) pos);
            if (metaMachine == null || metaMachine == this || !this.isValidModule(metaMachine))
                continue;
            IModularMachineModule module = (IModularMachineModule) metaMachine;
            recomputed.add(module);
            if (recomputed.size() < this.getMaxModuleCount()) continue;
            break;
        }
        for (IModularMachineModule iModularMachineModule : recomputed) {
            if (this.modules.contains(iModularMachineModule) && iModularMachineModule.getHost() == this) continue;
            iModularMachineModule.connectToHost(this);
            if (iModularMachineModule instanceof NanochipModuleMachine) {
                NanochipModuleMachine nanochipModule = (NanochipModuleMachine) iModularMachineModule;
                nanochipModule.onHostLinked();
            }
        }
        for (IModularMachineModule iModularMachineModule : new ArrayList<IModularMachineModule>(this.modules)) {
            if (recomputed.contains(iModularMachineModule)) continue;
            iModularMachineModule.removeFromHost(this);
        }
        if (this.modules.size() != recomputed.size() || !this.modules.containsAll(recomputed)) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] NAC @{} \u6a21\u5757\u96c6\u5408\u6536\u655b\u5f02\u5e38\uff1a\u96c6\u5408 {} \u4e2a / \u672c\u6b21\u91cd\u7b97 {} \u4e2a\uff08\u9884\u671f\u76f8\u7b49\uff09",
                new Object[] { this.getPos(), this.modules.size(), recomputed.size() }
            );
        }
    }

    private List<BlockPos> adoptRestoredModuleSlots(Level level) {
        if (this.restoredSlotsSettled) {
            return List.of();
        }
        List<BlockPos> restored = this.restoredModuleSlots;
        if (restored.isEmpty()) {
            this.restoredSlotsSettled = true;
            return List.of();
        }
        for (BlockPos pos : restored) {
            if (level.isLoaded(pos)) continue;
            return List.of();
        }
        for (int i = 0; i < restored.size(); ++i) {
            BlockPos pos;
            pos = restored.get(i);
            Block block = level.getBlockState(pos).getBlock();
            if (
                NanochipDiagnostics.isModuleControllerBlock(block) ||
                    block == NanochipBlocks.MESH_INTERFACE_CASING.get()
            ) continue;
            this.restoredSlotsSettled = true;
            this.restoredModuleSlots = List.of();

            return List.of();
        }
        this.restoredSlotsSettled = true;
        this.restoredModuleSlots = List.of();
        this.cachedModuleSlots = List.copyOf(restored);
        this.lastMatchedModuleSlots.clear();
        this.lastMatchedModuleSlots.addAll(restored);

        return this.cachedModuleSlots;
    }

    public boolean isModuleConnected(
        IModularMachineModule<NanochipAssemblyComplexMachine, ?> module
    ) {
        return NanochipModuleLinkHost.isModuleConnected(this, module);
    }

    @Override
    public void scanAndConnectModules() {
        IModularMachineHost.super.scanAndConnectModules();
        this.refreshModulesFromStructure();
    }

    public void onLoad() {
        Level loadLevel;
        super.onLoad();
        if (!this.isRemote() && this.isFormed() && this.getParts().isEmpty()) {
            this.getMultiblockState().setError(MultiblockState.UNLOAD_ERROR);
        }
        this.joinQuietUntilTick = (loadLevel = this.getLevel()) == null ? -10000L : loadLevel.getGameTime() + 200L;
        this.resyncRequested.set(false);
        this.lastForcedResyncTick = -10000L;
        this.lastNacSlotPartCount = -1;
        this.nacSlotHeartbeat = -1;
        if (this.getLevel() != null && !this.getLevel().isClientSide) {
            this.unsubscribeModuleRefresh();
            this.moduleRefreshSub = this.subscribeServerTick(this::tickModuleRefresh);
            this.pipeGraph.markDirty();
            this.reconcileRoutingMode();
            if (GTLModularConfig.isNanochipGridPowerEnabled()) {
                UUID gridUser = this.resolveGridUser();
            }
        }
    }

    public void onUnload() {
        this.unsubscribeModuleRefresh();
        super.onUnload();
    }

    private void unsubscribeModuleRefresh() {
        if (this.moduleRefreshSub != null) {
            this.moduleRefreshSub.unsubscribe();
            this.moduleRefreshSub = null;
        }
    }

    private void recoverLoadPartsIfNeeded() {}

    private boolean invalidateThenRequestUpstreamRebuild(
        Level level, MultiblockState state, long now
    ) {
        if (level instanceof ServerLevel) {
            ServerLevel serverLevel = (ServerLevel) level;
            ++this.loadPartsInvalidateCount;
            this.loadPartsInvalidateLastTick = now;
            this.onStructureInvalid();
            MultiblockWorldSavedData worldData = MultiblockWorldSavedData.getOrCreate((ServerLevel) serverLevel);
            worldData.removeMapping(state);
            worldData.addAsyncLogic((IMultiController) this);
            this.invalidateStructurePending = true;

            return true;
        }
        return false;
    }

    private boolean requestUpstreamStructureRecheck(Level level, MultiblockState state, long now) {
        if (state.cache == null || state.cache.isEmpty()) {
            return false;
        }
        LongIterator cacheIterator = state.cache.longIterator();
        while (cacheIterator.hasNext()) {
            BlockState bs;
            BlockPos pos = BlockPos.of((long) cacheIterator.nextLong());
            if (
                pos.equals((Object) this.getPos()) ||
                    (bs = level.getBlockState(pos)).getBlock() instanceof ActiveBlock ||
                    level.getBlockEntity(pos) instanceof IMachineBlockEntity
            ) continue;

            state.onBlockStateChanged(pos, bs);
            return true;
        }
        return false;
    }

    private boolean hasRegisteredParts() {
        List parts = this.getParts();
        return parts != null && !parts.isEmpty();
    }

    private void crossCheckStructureCells() {
        int ours;
        MultiblockState state = this.getMultiblockState();
        if (state == null) {
            return;
        }
        int upstream = state.cache == null ? -1 : state.cache.size();
        if (upstream != (ours = NanochipComplexPattern.hostCheckCells().length / 3)) {}
    }

    private void payModuleEnergy() {
        Level level = this.getLevel();
        if (level == null || level.isClientSide || GTLModularConfig.isNanochipFreeEnergyEnabled()) {
            return;
        }
        long demand = 0L;
        for (IModularMachineModule m : this.getModules()) {
            if (!(m instanceof NanochipModuleMachine module) || !module.isFormed() || !module.drawingFromHost()) {
                continue;
            }
            demand = saturatingAdd(demand, module.getExposedEuPerTick());
        }
        if (demand <= 0L) {
            return;
        }
        EnergyContainerList e = this.getEnergyContainer();
        if (e != null) {
            e.changeEnergy(-demand);
        }
    }

    private void tickModuleRefresh() {
        Level level = this.getLevel();
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        if (!level.isClientSide && now % 20L == 0L) {
            int hatch = Math.max(1, this.countThreadHatchThreads());
            if (hatch != this.syncedThreadHatchThreads) {
                this.syncedThreadHatchThreads = hatch;
            }
            this.refreshWirelessTier();
        }
        this.recoverLoadPartsIfNeeded();
        this.mirrorBindGuard.tick(this);
        this.confirmFoldedPattern();
        this.tickNacSlotHeartbeat();
        this.payModuleEnergy();
        this.distributeModuleEnergy(now);
        if (GTLModularConfig.isNanochipOriginalMode()) {
            return;
        }
        if (this.consumePendingResync(now)) {
            return;
        }
        if (this.lastRescanTick >= 0L && now - this.lastRescanTick < 20L) {
            return;
        }
        this.lastRescanTick = now;
        this.scanAndConnectModules();
    }

    private boolean consumePendingResync(long now) {
        if (!this.resyncRequested.getAndSet(false)) {
            return false;
        }
        if (now < this.joinQuietUntilTick) {
            return false;
        }
        if (now - this.lastForcedResyncTick < 20L) {
            this.resyncRequested.set(true);
            return false;
        }
        this.lastForcedResyncTick = now;
        this.lastRescanTick = now;
        this.scanAndConnectModules();
        return true;
    }

    public void requestCoalescedResync() {
        this.resyncRequested.set(true);
    }

    private void distributeModuleEnergy(long now) {
        if (this.lastEnergyDistributeTick >= 0L && now - this.lastEnergyDistributeTick < 20L) {
            return;
        }
        this.lastEnergyDistributeTick = now;
        if (!this.isFormed() || !this.isWorkingEnabled()) {
            return;
        }
        // 否则同一份电会扣两次。
        if (GTLModularConfig.isNanochipFreeEnergyEnabled() || GTLModularConfig.isNanochipGridPowerEnabled()) {
            return;
        }
        EnergyContainerList e = this.getEnergyContainer();
        if (e == null) {
            return;
        }
        long unitCapacity = this.getMaxInputPower();
        boolean onDemand = this.isEnergySourceEffectivelyUnlimited();
        long obtainable = this.getObtainableEnergyEU();
        long storedForLog = e.getEnergyStored();
        ArrayList<NanochipModuleMachine> mods = new ArrayList<NanochipModuleMachine>();
        for (IModularMachineModule m : this.getModules()) {
            NanochipModuleMachine mm;
            if (
                !(m instanceof NanochipModuleMachine) || !(mm = (NanochipModuleMachine) m).isFormed() ||
                    !mm.drawingFromHost()
            ) continue;
            mods.add(mm);
        }
        mods.sort(Comparator.comparingInt(NanochipModuleMachine::energyPriority).reversed());
        for (NanochipModuleMachine mm : mods) {
            NanochipModuleKind kind = mm.getModuleKind();
            int maxTicks = kind == null ? 100 : kind.maxRecipeTicks();
            mm.setBufferCapacity(
                NanochipAssemblyComplexMachine.saturatingMul(
                    NanochipAssemblyComplexMachine.saturatingMul(unitCapacity, 2L),
                    maxTicks
                )
            );
            long room = mm.getBufferCapacityEU() - mm.getBufferEU();
            if (room <= 0L) continue;
            long avail = obtainable;
            if (avail <= 0L) break;
            long want = Math.min(room, avail);
            long taken = -e.changeEnergy(-want);
            boolean synthesized = false;
            if (taken <= 0L) {
                if (!onDemand) continue;
                taken = want;
                synthesized = true;
                this.logUnlimitedEnergyAssist(
                    "\u4e3b\u673a\u704c\u6a21\u5757\u7f13\u5b58", want, storedForLog
                );
            }
            long got = mm.fillBufferEU(taken);
            if (!synthesized && got < taken) {
                e.changeEnergy(taken - got);
            }
            this.drawAccumulator = NanochipAssemblyComplexMachine.saturatingAdd(this.drawAccumulator, got);
        }
    }

    @Override
    public int getMaxModuleCount() {
        return NanochipModuleLinkHost.getMaxModuleCount();
    }

    @Override
    public Set<IModularMachineModule<NanochipAssemblyComplexMachine, ?>> getModuleSet() {
        return this.modules;
    }

    @Override
    public BlockPos[] getModuleScanPositions() {
        return NanochipModuleLinkHost.getModuleScanPositions(this);
    }

    @Override
    public List<ModuleRenderInfo> getModulesForRendering() {
        return NanochipModuleLinkHost.getModulesForRendering(this);
    }

    private void snapshotModuleSlots() {
        List<BlockPos> matched;
        try {
            matched = NanochipComplexPattern.moduleSlotsOf(this.getMultiblockState());
        } catch (RuntimeException e) {

            return;
        }
        ArrayList<BlockPos> sorted = new ArrayList<BlockPos>(matched);
        sorted.sort(
            Comparator.comparingInt((BlockPos p) -> p.getX())
                .thenComparingInt((BlockPos p) -> p.getY())
                .thenComparingInt((BlockPos p) -> p.getZ())
        );
        this.cachedModuleSlots = List.copyOf(sorted);
        this.lastMatchedModuleSlots.clear();
        this.lastMatchedModuleSlots.addAll(sorted);
    }

    public int moduleSlotCount() {
        return NanochipModuleLinkHost.moduleSlotCount(this.cachedModuleSlots);
    }

    public void onStructureFormed() {
        Level level;
        super.onStructureFormed();
        this.publishNacSlots();
        this.nacSlotHeartbeat = 0;
        this.lastNacSlotPartCount = this.getParts() == null ? -1 : this.getParts().size();
        MultiblockState formedState = this.getMultiblockState();
        if (formedState != null && formedState.hasError()) {
            formedState.setError(null);
        }
        if ((level = this.getLevel()) instanceof ServerLevel) {
            ServerLevel formedServerLevel = (ServerLevel) level;
            if (formedState != null) {
                MultiblockWorldSavedData.getOrCreate((ServerLevel) formedServerLevel)
                    .addMapping(formedState);
            }
        }
        this.registerGridPowerHandler();
        this.refreshWirelessTier();
        this.snapshotModuleSlots();
        this.pipeGraph.markDirty();
        this.reconcileRoutingMode();
        Level formedLevel = this.getLevel();
        if (formedLevel instanceof ServerLevel) {
            ServerLevel formedServer = (ServerLevel) formedLevel;
            formedServer.getServer().execute(this::scanAndConnectModules);
        } else {
            this.scanAndConnectModules();
        }
        this.updateSyncedTexts();
        this.reportRefreshResult();
    }

    private void clearModuleBuffers() {
        for (IModularMachineModule m : this.getModules()) {
            if (!(m instanceof NanochipModuleMachine)) continue;
            NanochipModuleMachine mm = (NanochipModuleMachine) m;
            mm.clearBufferEU();
        }
    }

    public void onStructureInvalid() {
        super.onStructureInvalid();
        this.clearThreadPart();
        this.clearNacSlots();
        this.unregisterGridPowerHandler();
        this.lastNacSlotPartCount = -1;
        Level bufLevel = this.getLevel();
        if (bufLevel instanceof ServerLevel) {
            ServerLevel bufServer = (ServerLevel) bufLevel;
            bufServer.getServer().execute(this::clearModuleBuffers);
        } else {
            this.clearModuleBuffers();
        }
        int dropped = this.modules.size();
        Level invalidLevel = this.getLevel();
        this.moduleDisconnectDeadline = invalidLevel == null ? -1L : invalidLevel.getGameTime() + 100L;
        this.pipeGraph.clear();
    }

    public void onMachineRemoved() {
        this.safeClearModules();
    }

    public boolean keepSubscribing() {
        return true;
    }

    public void onPartUnload() {
        super.onPartUnload();
        this.clearThreadPart();
    }

    public static String describeStructureFailure(MultiblockState state) {
        return NanochipDiagnostics.describeStructureFailure(state);
    }

    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        if (!forDrop) {
            tag.put("GTLModularNanochipCalibration", this.calibration.save());
            tag.put("GTLModularNanochipVacuum", this.vacuumNetwork.save());
        }
        if (!forDrop && !this.cachedModuleSlots.isEmpty()) {
            long[] packed = new long[this.cachedModuleSlots.size()];
            for (int i = 0; i < packed.length; ++i) {
                packed[i] = this.cachedModuleSlots.get(i).asLong();
            }
            tag.putLongArray(NBT_MODULE_SLOTS, packed);
        }
    }

    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        if (tag.contains("GTLModularNanochipCalibration")) {
            this.calibration.load(tag.getCompound("GTLModularNanochipCalibration"));
        }
        if (tag.contains("GTLModularNanochipVacuum")) {
            this.vacuumNetwork.load(tag.getCompound("GTLModularNanochipVacuum"));
        }
        if (tag.contains(NBT_MODULE_SLOTS)) {
            long[] packed = tag.getLongArray(NBT_MODULE_SLOTS);
            ArrayList<BlockPos> restored = new ArrayList<BlockPos>(packed.length);
            for (long v : packed) {
                restored.add(BlockPos.of((long) v));
            }
            restored.sort(
                Comparator.comparingInt((BlockPos p) -> p.getX())
                    .thenComparingInt((BlockPos p) -> p.getY())
                    .thenComparingInt((BlockPos p) -> p.getZ())
            );
            this.restoredModuleSlots = List.copyOf(restored);
            this.restoredSlotsSettled = false;
        }
    }

    protected IFancyConfigurator createConfigurators() {
        return null;
    }

    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        if (panel != null) {
            return;
        }
    }

    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
        if (textList != null) {
            return;
        }
        if (this.isFormed() && !this.hasRegisteredParts()) {
            NanochipStateSync.replaceUnreadyTierDisplay(textList);
        }
        if (this.isFormed() && !this.hasRegisteredParts()) {
            NanochipStateSync.appendUnreadyLines(textList);
        }
        if (!this.isFormed()) {
            NanochipStateSync.appendNotFormedLine(textList);
            return;
        }
        NanochipStateSync.replaceMaxPowerWithGridTotal(this, textList);
        NanochipStateSync.addMirrorBindingDisplay(textList);
        if (this.getLevel() instanceof ServerLevel) {
            long t = this.getLevel().getGameTime();
            if (this.lastUiRefreshTick < 0L || t - this.lastUiRefreshTick >= 60L) {
                this.lastUiRefreshTick = t;
                this.updateSyncedTexts();
            }
        }
        boolean full = "\u5168\u6d41\u7a0b\u6863".equals(this.syncedMode);
        NanochipStateSync.appendModuleLine(this, textList);
    }

    public String toString() {
        return String.format(
            Locale.ROOT,
            "NAC[%s, \u6a21\u5f0f=%s, \u5e76\u884c=%d, \u6821\u51c6=%s, \u6821\u51c6\u5206\u6bcd=%s]",
            this.getPos(),
            this.syncedMode,
            this.syncedParallelShown,
            this.syncedCalibrationText,
            this.syncedFullWindowDenominator ? "\u539f\u7248\u56fa\u5b9a 100000" : "\u5df2\u8bb0\u5f55\u6570"
        );
    }
}
