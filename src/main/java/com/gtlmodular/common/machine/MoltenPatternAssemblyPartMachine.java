package com.gtlmodular.common.machine;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfigurator;
import com.gregtechceu.gtceu.api.gui.widget.IntInputWidget;
import com.gregtechceu.gtceu.api.gui.widget.ToggleButtonWidget;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.common.item.IntCircuitBehaviour;
import com.gregtechceu.gtceu.integration.ae2.gui.widget.AETextInputButtonWidget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.loading.FMLEnvironment;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.AEProcessingPattern;
import com.gtladd.gtladditions.api.machine.IWidePatternBuffer;
import com.gtladd.gtladditions.api.machine.IWidePatternSlot;
import com.gtladd.gtladditions.api.machine.logic.GTLAddMultipleTypeRecipesLogic;
import com.gtladd.gtladditions.integration.ae2.MEBufferPatternHelperExtensions;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.compat.EnhancedcoreIvModeCompat;
import com.gtlmodular.common.compat.SupbMutableMachineCompat;
import com.gtlmodular.common.config.GTLModularConfig;
import com.gtlmodular.common.item.PatternArchiveItem;
import com.gtlmodular.common.machine.engine.HostTableRule;
import com.gtlmodular.common.machine.engine.IThreadBatchLogic;
import com.gtlmodular.common.machine.engine.ThreadedRecipeLogic;
import com.gtlmodular.common.machine.pattern.naming.BufferAutoNaming;
import com.gtlmodular.common.machine.pattern.wide.WideAmounts;
import com.gtlmodular.common.machine.tentacle.NyarlathotepsTentacleMachine;
import com.lowdragmc.lowdraglib.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.util.ClickData;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.SlotWidget;
import com.lowdragmc.lowdraglib.gui.widget.TankWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.misc.FluidTransferList;
import com.lowdragmc.lowdraglib.misc.ItemStackTransfer;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import com.lowdragmc.lowdraglib.syncdata.managed.IRef;
import it.unimi.dsi.fastutil.ints.Int2ReferenceMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongMaps;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.gtlcore.gtlcore.api.gui.MEPatternCatalystUIManager;
import org.gtlcore.gtlcore.api.machine.trait.ILockRecipe;
import org.gtlcore.gtlcore.client.gui.MEStorageConfiguratorTabLayout;
import org.gtlcore.gtlcore.common.data.GTLItems;
import org.gtlcore.gtlcore.common.machine.multiblock.part.PaginationUIManager;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferPartMachine;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferPartMachineBase;
import org.gtlcore.gtlcore.common.machine.multiblock.part.ae.MEPatternBufferRecipeHandlerTrait;
import org.gtlcore.gtlcore.config.AECraftingEngine;
import org.gtlcore.gtlcore.config.ConfigHolder;
import org.gtlcore.gtlcore.integration.ae2.AEUtils;
import org.gtlcore.gtlcore.integration.ae2.pattern.PatternQuickUploadMetadata;
import org.gtlcore.gtlcore.integration.ae2.widget.AEPatternViewExtendSlotWidget;
import org.gtlcore.gtlcore.utils.datastructure.Int128;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.WeakHashMap;

public class MoltenPatternAssemblyPartMachine extends MEPatternBufferPartMachine
    implements IWidePatternBuffer {

    public static final int PATTERNS_PER_ROW = 16;
    public static final int ROWS_PER_PAGE = 10;
    public static final int PER_PAGE = PATTERNS_PER_ROW * ROWS_PER_PAGE;
    public static final int CAPACITY_ROWS_PER_PAGE = 8;
    public static final int CAPACITY_PER_PAGE = PATTERNS_PER_ROW * CAPACITY_ROWS_PER_PAGE;

    private static final int UI_HEIGHT_EXTRA = -8;

    private static final int MIN_TIER = 2;
    private static final int MAX_TIER = 11;

    public static final int MAX_PAGES = 5;

    public static final int MIN_FOA_MULTIPLIER = 1;
    public static final int MAX_FOA_MULTIPLIER = 30;
    public static final int DEFAULT_FOA_MULTIPLIER = 15;

    public static final int MIN_SCALE = 1;
    public static final int MAX_SCALE = 100;

    public static boolean PATTERN_REWRITE_DISABLED = true;

    private static final int AUTO_SWITCH_INTERVAL_TICKS = 20;
    private static final int AUTO_SWITCH_GRACE_TICKS = 40;
    private static final int AUTO_SWITCH_BLOCK_TICKS = 200;

    private static final int AUTO_SWITCH_STOCKLESS_TICKS = 600;

    public static boolean COLD_SLOT_CACHE_HEAL = true;

    /** 两次重识别之间至少隔这么多 tick（重识别会扫配方表 ⇒ 必须限频）。 */
    private static final int COLD_SLOT_HEAL_INTERVAL_TICKS = 200;

    private static final int COLD_SLOT_HEAL_BUDGET = 64;

    public static boolean enableActiveCustomNaming = true;

    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        MoltenPatternAssemblyPartMachine.class,
        MEPatternBufferPartMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    private final int tier;

    private final PaginationUIManager paginationUIManager;

    @DescSynced
    private int activeRecipeTypeIndex = 0;

    @DescSynced
    private int modeCursorIndex = 0;

    private boolean modeCursorTouched = false;

    private ResourceLocation boundModeType;

    private boolean boundModePendingResolve;

    private final BufferAutoNaming.State naming = new BufferAutoNaming.State();

    private static final String NBT_AUTO_NAME = "gtlmodular$auto_name";

    /** 落盘上界：名字表最多存这么多条模式（防坏档 / 防 NBT 无界膨胀；读侧同样上界）。 */
    private static final int MAX_SAVED_MODE_NAMES = 64;

    /** 落盘上界：单条名字最多这么多字符（超过 ⇒ 截断/读侧丢弃，绝不让坏 NBT 变成巨串）。 */
    private static final int MAX_SAVED_NAME_LENGTH = 128;

    private int[] slotRecipeType;

    private long[] slotTypeCandidates;

    private long[] slotTypeRetryAt;

    private int pendingManualModeIndex = -1;

    private TickableSubscription autoSwitchSubscription;

    private int formedNudgeTicks = FormedRenderSyncNudge.WINDOW_TICKS;

    private int clientRebakeLeft = 40;

    /** 客户端同步诊断日志额度（有界，避免刷日志；只为定位「名单到底到没到客户端」）。 */
    private int clientSyncDiagLeft = 6;

    private int autoSwitchCooldown;

    private int pendingAutoSwitchType = -1;

    private long pendingAutoSwitchDeadline;

    /** 「切过去但没跑起来」的类型 → 拉黑到期时间（gameTime），防止两个模式来回横跳。 */
    private final Map<Integer, Long> autoSwitchBlockedUntil = new HashMap<>();

    private long activeModeBusySince = -1L;

    private int diagActivePatterns;
    private int diagActiveStock;
    private int diagActiveCold;

    private long coldSlotHealNextTick;
    private final Set<Integer> coldSlotHealTried = new HashSet<>();
    private final Map<Integer, ItemStack> coldSlotHealPattern = new HashMap<>();
    private int coldSlotHealWarmed;

    private static final int PATTERN_SYNC_MARK_LOG_LIMIT = 8;
    private int patternSyncMarkLogLeft = PATTERN_SYNC_MARK_LOG_LIMIT;

    // · 起步容量**不得小于**「已用最高槽 + RESERVE」⇒ 读档必须回填（否则截断丢样板 ✗）；
    // 为什么本档只能做"部分惰性"✗：父类必须保持具体类 MEPatternBufferPartMachine
    // 换父类会立刻失去刚打通的 IV 样板仓/超级冶炼炉兼容）⇒ 基类构造期仍会建满
    private static final int LAZY_INITIAL_CAPACITY = 32;
    private static final int LAZY_MIN_GROW_STEP = 16;
    private static final int LAZY_RESERVE = 2;
    private static final boolean LAZY_CAPACITY_ENABLED = false;

    /** 扩容/回填诊断日志的条数上限（每台机器每次加载；防止 640 槽刷屏）。 */
    private static final int LAZY_CAPACITY_LOG_LIMIT = 4;

    private int lazyCapacityLogCount;

    private int patternCapacity() {
        ItemStackTransfer inventory = getPatternInventory();
        return inventory == null ? maxPatternCount : inventory.getSlots();
    }

    private boolean growCapacityFor(int needed) {
        ItemStackTransfer inventory = getPatternInventory();
        if (inventory == null) {
            return false;
        }
        int cap = Math.min(maxPatternCount, Math.max(1, inventory.getSlots()));
        int want = Math.min(maxPatternCount, Math.max(needed, cap + LAZY_MIN_GROW_STEP));
        if (want <= cap) {
            return false;
        }
        inventory.setSize(want);
        if (lazyCapacityLogCount < LAZY_CAPACITY_LOG_LIMIT) {
            lazyCapacityLogCount++;
        }
        return true;
    }

    /** 批量写入前的扩容：一次到位，避免逐槽 +{@value #LAZY_MIN_GROW_STEP} 的抖动（原惰性总成同款）。 */
    private boolean growCapacityForBatchInsert(int count) {
        return count > 0 && growCapacityFor(count + LAZY_RESERVE);
    }

    private void ensureCapacityForSlot(int slot) {
        if (!LAZY_CAPACITY_ENABLED) {
            return;
        }
        if (slot < 0 || slot >= maxPatternCount) {
            return;
        }
        if (slot >= patternCapacity()) {
            growCapacityFor(slot + 1 + LAZY_RESERVE);
        }
    }

    private void restoreFullCapacity(String phase) {
        try {
            ItemStackTransfer inventory = getPatternInventory();
            if (inventory == null) {
                return;
            }
            int cap = Math.min(maxPatternCount, Math.max(1, inventory.getSlots()));
            if (cap >= maxPatternCount) {
                return;
            }
            ItemStack[] saved = new ItemStack[cap];
            for (int i = 0; i < cap; i++) {
                try {
                    saved[i] = inventory.getStackInSlot(i).copy();
                } catch (Throwable ignored) {
                    saved[i] = ItemStack.EMPTY;
                }
            }
            inventory.setSize(maxPatternCount);
            int restored = 0;
            for (int i = 0; i < saved.length; i++) {
                if (saved[i] != null && !saved[i].isEmpty()) {
                    try {
                        inventory.setStackInSlot(i, saved[i]);
                        restored++;
                    } catch (Throwable ignored) {}
                }
            }

        } catch (Throwable t) {

        }
    }

    private boolean archiveRescanAfterLoad = false;

    private void initLazyCapacity() {
        if (!LAZY_CAPACITY_ENABLED) {
            restoreFullCapacity("构造期");
            return;
        }
        try {
            ItemStackTransfer inventory = getPatternInventory();
            if (inventory == null) {
                return;
            }
            int start = Math.min(LAZY_INITIAL_CAPACITY, maxPatternCount);
            int before = Math.min(maxPatternCount, Math.max(1, inventory.getSlots()));
            if (before > start) {
                inventory.setSize(start);
            }
        } catch (Throwable t) {

        }
    }

    private void backfillCapacityAfterLoad() {
        if (!LAZY_CAPACITY_ENABLED) {
            // 否则读档后高槽样板对 AE 不可见（用户实测现象）。详见 restoreFullCapacity 的注释 ✓
            restoreFullCapacity("读档");
            // （可能已经很旧的）样板表也要重读一次，否则就会出现"机器空 / AE 有一堆"的双向不一致 ✗。
            archiveRescanAfterLoad = true;
            return;
        }
        try {
            ItemStackTransfer inventory = getPatternInventory();
            if (inventory == null) {
                return;
            }
            int capBefore = Math.min(maxPatternCount, Math.max(1, inventory.getSlots()));
            int highestUsed = -1;
            for (int i = 0; i < capBefore; i++) {
                ItemStack s = inventory.getStackInSlot(i);
                if (s != null && !s.isEmpty()) {
                    highestUsed = i;
                }
            }
            int wanted = highestUsed + 1 + LAZY_RESERVE;
            if (wanted > capBefore) {
                growCapacityFor(wanted);
            }

        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 样板仓容量回填失败（已忽略，不影响读档）: {}", t.toString());
        }
    }

    private final Map<Integer, ResourceLocation> manualSlotTypes = new HashMap<>();

    @DescSynced
    private int manualAssignSlot = 1;

    @DescSynced
    private String manualAssignTypeId = "";

    @DescSynced
    private int patternScale = 1;

    @DescSynced
    private int patternDivScale = 1;

    @DescSynced
    private boolean isOutputMode = true;

    @DescSynced
    private boolean foaMode = false;

    @DescSynced
    private int foaMultiplier = DEFAULT_FOA_MULTIPLIER;

    private List<IPatternDetails> rewrittenPatterns;

    private final IdentityHashMap<IPatternDetails, IPatternDetails> rewrittenToOriginal = new IdentityHashMap<>();

    private final ArrayDeque<Integer> catalystWarmSlots = new ArrayDeque<>();

    private final Set<Integer> catalystWarmQueued = new HashSet<>();

    private final TreeSet<Integer> catalystRetrySlots = new TreeSet<>();

    private int catalystSupplyTicker;

    private boolean catalystLoadWarmDone;

    private List<IPatternDetails> catalystFilteredPatterns;

    private long catalystFilterFingerprint = Long.MIN_VALUE;

    private final IdentityHashMap<IPatternDetails, IPatternDetails> catalystFilterToOriginal = new IdentityHashMap<>();

    /** 催化剂供给状态版本：标记增删时 +1，用来让 AE 样板表缓存失效。 */
    private int catalystSupplyVersion;

    private int patternTableVersion;

    private int catalystRetryCursor;

    /** 已供给槽审计的环形起点（每轮最多审计 2 个，防止玩家取走标记后无人感知）。 */
    private int catalystAuditCursor;

    /** 审计用的临时列表（复用，避免每轮分配）。 */
    private final List<Integer> catalystAuditScratch = new ArrayList<>();

    /** 「解不出配方」的槽位短时退避（gameTime）：防止推料热路径每次都全表扫配方。 */
    private final Map<Integer, Long> catalystResolveBackoff = new HashMap<>();

    private static final long CATALYST_RESOLVE_BACKOFF_TICKS = 200L;

    /** 读档后最多给多少个「非空样板槽」排入一次电路/催化剂热扫（有界，避免大仓读档卡顿）。 */
    private static final int CATALYST_LOAD_WARM_LIMIT = 64;

    /** 「按解析出的配方自动补槽级电路」总开关（一行回退）。 */
    public static boolean AUTO_CIRCUIT_FROM_RECIPE = true;

    private final Map<Integer, Integer> autoCircuitSlots = new HashMap<>();

    public static boolean WIDE_SLOT_STORAGE = true;

    @Override
    protected MEPatternBufferPartMachineBase.InternalSlot createInternalSlot(int index) {
        if (!WIDE_SLOT_STORAGE) {
            return super.createInternalSlot(index);
        }
        return new WidePatternBufferInternalSlot(index);
    }

    public Object2ObjectOpenHashMap<AEKey, Int128> gtlmodular$wideStockSnapshot() {
        Object2ObjectOpenHashMap<AEKey, Int128> merged = new Object2ObjectOpenHashMap<>();
        if (!WIDE_SLOT_STORAGE) {
            return merged;
        }
        try {
            for (int i = 0; i < getInternalSlotCount(); i++) {
                var slot = getInternalSlot(i);
                if (!(slot instanceof WidePatternBufferInternalSlot wide)) {
                    continue;
                }
                for (var entry : wide.wideInputs().entrySet()) {
                    AEKey key = entry.getKey();
                    Int128 value = entry.getValue();
                    if (key == null || value == null || value.compareTo(Int128.ZERO()) <= 0) {
                        continue;
                    }
                    Int128 prev = merged.get(key);
                    merged.put(key, prev == null ? value.copy() : Int128.sum(prev, value));
                }
            }
        } catch (Throwable ignored) {
            merged.clear();
        }
        return merged;
    }

    @Override
    public Object2ObjectOpenHashMap<AEKey, Int128> widePending() {
        return gtlmodular$wideStockSnapshot();
    }

    @Override
    public IWidePatternSlot wideSlot(int index) {
        if (!WIDE_SLOT_STORAGE || index < 0 || index >= getInternalSlotCount()) {
            return null;
        }
        var slot = getInternalSlot(index);
        return slot instanceof WidePatternBufferInternalSlot wide ? wide : null;
    }

    @Override
    public int wideSlotCount() {
        return WIDE_SLOT_STORAGE ? getInternalSlotCount() : 0;
    }

    public class WidePatternBufferInternalSlot
        extends MEPatternBufferPartMachine.PatternBufferInternalSlot
        implements IWidePatternSlot {

        private final Object2ObjectOpenHashMap<AEKey, Int128> wideInputs = new Object2ObjectOpenHashMap<>();

        WidePatternBufferInternalSlot(int index) {
            super(index);
        }

        @Override
        public Object2ObjectOpenHashMap<AEKey, Int128> wideInputs() {
            return wideInputs;
        }

        @Override
        public boolean canPushWide(KeyCounter[] inputHolder) {
            return true;
        }

        @Override
        public Object2LongMap<AEItemKey> catalystItems() {
            return getItemCatalystInventory();
        }

        @Override
        public Object2LongMap<AEFluidKey> catalystFluids() {
            return getFluidCatalystInventory();
        }

        private boolean hasWideInputsOf(Class<?> kind) {
            for (AEKey key : wideInputs.keySet()) {
                if (kind.isInstance(key)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean isActive() {
            return hasPatternInSlot(getSlotIndex()) && !wideInputs.isEmpty();
        }

        @Override
        public boolean isItemActive(boolean simulate) {
            if (!hasPatternInSlot(getSlotIndex())) {
                return false;
            }
            if (hasWideInputsOf(AEItemKey.class)) {
                return true;
            }
            return simulate && (!sharedCatalystInventory.isEmpty() || !getCircuitForRecipe(getSlotIndex()).isEmpty() ||
                hasItemCatalystInventory() || hasVirtualItemSupply());
        }

        @Override
        public boolean isFluidActive(boolean simulate) {
            if (!hasPatternInSlot(getSlotIndex())) {
                return false;
            }
            if (hasWideInputsOf(AEFluidKey.class)) {
                return true;
            }
            return simulate &&
                (!sharedCatalystTank.isEmpty() || hasFluidCatalystInventory() || hasVirtualFluidSupply());
        }

        @Override
        public void add(AEKey what, long amount) {
            if (amount <= 0L || what == null) {
                return;
            }
            if (what instanceof AEItemKey itemKey && GTLItems.VIRTUAL_INGREDIENT.isIn(itemKey.getReadOnlyStack())) {
                super.add(what, amount);
                return;
            }
            WideAmounts.add(wideInputs, what, amount);
        }

        @Override
        public void pushPattern(KeyCounter[] inputHolder) {
            AEUtils.pushInputsToMEPatternBufferInventory(inputHolder, this::add);
            this.onContentsChanged.run();
        }

        @Override
        public Object2LongMap<ItemStack> getItemStackInputMap() {
            Object2LongOpenHashMap<ItemStack> map = new Object2LongOpenHashMap<>();
            for (var entry : wideInputs.entrySet()) {
                if (entry.getKey() instanceof AEItemKey itemKey && entry.getValue() != null) {
                    long amount = entry.getValue().longValue();
                    if (amount > 0L) {
                        map.addTo(itemKey.toStack(1), amount);
                    }
                }
            }
            return map;
        }

        @Override
        public Object2LongMap<FluidStack> getFluidStackInputMap() {
            Object2LongOpenHashMap<FluidStack> map = new Object2LongOpenHashMap<>();
            for (var entry : wideInputs.entrySet()) {
                if (entry.getKey() instanceof AEFluidKey fluidKey && entry.getValue() != null) {
                    long amount = entry.getValue().longValue();
                    if (amount > 0L) {
                        map.addTo(FluidStack.create(fluidKey.getFluid(), 1L), amount);
                    }
                }
            }
            return map;
        }

        @Override
        public ObjectList<ItemStack> getLimitItemStackInput() {
            ObjectList<ItemStack> out = WideAmounts.limitItems(wideInputs);
            appendLimitItemCatalystInputs(out);
            appendVirtualItemInputs(out);
            return out;
        }

        @Override
        public ObjectList<FluidStack> getLimitFluidStackInput() {
            ObjectList<FluidStack> out = WideAmounts.limitFluids(wideInputs);
            appendLimitFluidCatalystInputs(out);
            appendVirtualFluidInputs(out);
            return out;
        }

        @Override
        public boolean handleItemInternal(
            Object2LongMap<Ingredient> left, int leftCircuit, boolean simulate
        ) {
            if (left.isEmpty() && leftCircuit < 0) {
                return true;
            }
            if (simulate && leftCircuit > 0 && leftCircuit != getCacheManager().getCircuitCache()) {
                return false;
            }
            var iterator = Object2LongMaps.fastIterator(left);
            while (iterator.hasNext()) {
                var entry = iterator.next();
                if (entry.getLongValue() <= 0L) {
                    iterator.remove();
                    continue;
                }
                Ingredient ingredient = entry.getKey();
                long need = entry.getLongValue();
                AEItemKey best = simulate ? WideAmounts.bestItemMatchSimulate(
                    ingredient, wideInputs, getItemCatalystInventory(), need
                ) : WideAmounts.bestItemMatch(ingredient, wideInputs, need);
                if (best == null) {
                    return false;
                }
            }
            if (!simulate) {
                var consume = Object2LongMaps.fastIterator(left);
                while (consume.hasNext()) {
                    var entry = consume.next();
                    AEItemKey best = WideAmounts.bestItemMatch(
                        entry.getKey(), wideInputs, entry.getLongValue()
                    );
                    if (best != null) {
                        WideAmounts.subtract(wideInputs, best, entry.getLongValue());
                        consume.remove();
                    }
                }
            }
            return true;
        }

        @Override
        public boolean handleFluidInternal(Object2LongMap<FluidIngredient> left, boolean simulate) {
            var iterator = Object2LongMaps.fastIterator(left);
            while (iterator.hasNext()) {
                var entry = iterator.next();
                if (entry.getLongValue() <= 0L) {
                    iterator.remove();
                    continue;
                }
                FluidIngredient ingredient = entry.getKey();
                long need = entry.getLongValue();
                AEFluidKey best = simulate ? WideAmounts.bestFluidMatchSimulate(
                    ingredient, wideInputs, getFluidCatalystInventory(), need
                ) : WideAmounts.bestFluidMatch(ingredient, wideInputs, need);
                if (best == null) {
                    return false;
                }
            }
            if (!simulate) {
                var consume = Object2LongMaps.fastIterator(left);
                while (consume.hasNext()) {
                    var entry = consume.next();
                    AEFluidKey best = WideAmounts.bestFluidMatch(
                        entry.getKey(), wideInputs, entry.getLongValue()
                    );
                    if (best != null) {
                        WideAmounts.subtract(wideInputs, best, entry.getLongValue());
                        consume.remove();
                    }
                }
            }
            return true;
        }

        @Override
        public CompoundTag serializeNBT() {
            CompoundTag tag = super.serializeNBT();
            tag.remove("inventory");
            tag.remove("fluidInventory");
            tag.put(WideAmounts.TAG_WIDE_INPUT, WideAmounts.write(wideInputs));
            return tag;
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            wideInputs.clear();
            if (tag.contains(WideAmounts.TAG_WIDE_INPUT, Tag.TAG_LIST)) {
                wideInputs.putAll(
                    WideAmounts.read(
                        tag.getList(WideAmounts.TAG_WIDE_INPUT, Tag.TAG_COMPOUND)
                    )
                );
                return;
            }
            super.deserializeNBT(tag);
            Object2LongOpenHashMap<AEItemKey> oldItems = super.getItemInventory();
            for (Object2LongMap.Entry<AEItemKey> entry : oldItems.object2LongEntrySet()) {
                WideAmounts.add(wideInputs, entry.getKey(), entry.getLongValue());
            }
            oldItems.clear();
            Object2LongOpenHashMap<AEFluidKey> oldFluids = super.getFluidInventory();
            for (Object2LongMap.Entry<AEFluidKey> entry : oldFluids.object2LongEntrySet()) {
                WideAmounts.add(wideInputs, entry.getKey(), entry.getLongValue());
            }
            oldFluids.clear();
        }
    }

    public static final int DEFAULT_OUTPUT_TRANSFER_LIMIT = 512;
    public static final int MIN_OUTPUT_TRANSFER_LIMIT = 1;
    public static final int MAX_OUTPUT_TRANSFER_LIMIT = 1024;

    private static final String TAG_PENDING_OUTPUTS = "gtlmodular$pending_outputs";
    private static final String TAG_OUTPUT_TRANSFER_LIMIT = "gtlmodular$output_transfer_limit";

    private Object2ObjectOpenHashMap<AEKey, Int128> pendingOutputs;

    private int outputTransferLimit = DEFAULT_OUTPUT_TRANSFER_LIMIT;

    private boolean pendingOutputTickerInstalled;

    private Object2ObjectOpenHashMap<AEKey, Int128> pending() {
        Object2ObjectOpenHashMap<AEKey, Int128> map = this.pendingOutputs;
        if (map == null) {
            map = new Object2ObjectOpenHashMap<>();
            this.pendingOutputs = map;
        }
        return map;
    }

    List<Ingredient> collectItemOutputs(List<Ingredient> left, boolean simulate) {
        if (!simulate) {
            try {
                WideAmounts.collectItemOutput(pending(), left);
                pokeOutputTicker();
            } catch (Throwable ignored) {}
        }
        return List.of();
    }

    List<FluidIngredient> collectFluidOutputs(List<FluidIngredient> left, boolean simulate) {
        if (!simulate) {
            try {
                WideAmounts.collectFluidOutput(pending(), left);
                pokeOutputTicker();
            } catch (Throwable ignored) {}
        }
        return List.of();
    }

    public int getOutputTransferLimit() {
        int configured = GTLModularConfig.getPatternOutputTransferLimit();
        this.outputTransferLimit = Math.max(
            MIN_OUTPUT_TRANSFER_LIMIT, Math.min(MAX_OUTPUT_TRANSFER_LIMIT, configured)
        );
        return this.outputTransferLimit;
    }

    /** 兼容旧调用方（没有 UI 在用）：写入机器字段并叫醒 ticker；下次取值仍以配置为准。 */
    public void setOutputTransferLimit(int value) {
        this.outputTransferLimit = Math.max(MIN_OUTPUT_TRANSFER_LIMIT, Math.min(MAX_OUTPUT_TRANSFER_LIMIT, value));
        pokeOutputTicker();
    }

    private void pokeOutputTicker() {
        try {
            if (getMainNode() != null && getMainNode().isReady()) {
                getMainNode().ifPresent((grid, node) -> grid.getTickManager().alertDevice(node));
            }
        } catch (Throwable ignored) {}
    }

    public boolean flushPendingOutputsNow() {
        try {
            if (getMainNode() == null || !getMainNode().isActive()) {
                return false;
            }
            IGrid grid = getMainNode().getGrid();
            if (grid == null) {
                return false;
            }
            WideAmounts.flushToNetwork(pending(), grid, actionSource, getOutputTransferLimit());
            return pending().isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private final class PendingOutputTicker implements IGridTickable {

        @Override
        public TickingRequest getTickingRequest(IGridNode node) {
            return new TickingRequest(
                ConfigHolder.INSTANCE.machines.MEPatternOutputMin,
                ConfigHolder.INSTANCE.machines.MEPatternOutputMax,
                false,
                true
            );
        }

        @Override
        public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
            try {
                if (getMainNode() == null || !getMainNode().isActive()) {
                    return TickRateModulation.SLEEP;
                }
                if (pending().isEmpty()) {
                    return TickRateModulation.SLEEP;
                }
                IGrid grid = getMainNode().getGrid();
                if (grid == null) {
                    return TickRateModulation.SLOWER;
                }
                boolean remaining = WideAmounts.flushToNetwork(
                    pending(), grid, actionSource, getOutputTransferLimit()
                );
                return remaining ? TickRateModulation.URGENT : TickRateModulation.SLOWER;
            } catch (Throwable ignored) {
                return TickRateModulation.SLOWER;
            }
        }
    }

    /** 装产物池 ticker（幂等；只在 {@code onLoad} 里调一次）。 */
    private void installPendingOutputTicker() {
        if (pendingOutputTickerInstalled) {
            return;
        }
        try {
            getMainNode().addService(IGridTickable.class, new PendingOutputTicker());
            pendingOutputTickerInstalled = true;
        } catch (Throwable ignored) {}
    }

    private void refundWideStorageToBuffer(int index) {
        try {
            var internal = getInternalSlotOrNull(index);
            if (internal instanceof WidePatternBufferInternalSlot wide) {
                WideAmounts.refundSlot(pending(), wide.wideInputs());
                pokeOutputTicker();
            }
        } catch (Throwable ignored) {}
    }

    private int circuitBackfillCursor;
    private boolean circuitBackfillDone;

    private static final int CIRCUIT_BACKFILL_PER_TICK = 8;

    private final Set<Integer> catalystSuppliedSlots = new HashSet<>();

    @DescSynced
    private int catalystViewSlot = 1;

    @DescSynced
    private boolean catalystPageOpen = false;

    transient CatalystAccessConfigurator activeCatalystPage;

    @DescSynced
    private boolean archiveAlignSlots = false;

    @DescSynced
    private boolean archiveIncludeSettings = false;

    @DescSynced
    private boolean archiveIncludeName = false;

    private final IntOpenHashSet archiveLandedSlots = new IntOpenHashSet();

    private boolean archiveBulkPatternWrite = false;

    void beginArchiveBulkWrite() {
        archiveBulkPatternWrite = true;
    }

    public MoltenPatternAssemblyPartMachine(IMachineBlockEntity holder, int tier) {
        this(holder, tier, slotsForTier(tier));
    }

    public MoltenPatternAssemblyPartMachine(IMachineBlockEntity holder, int tier, int slots) {
        super(holder, slots, IO.BOTH);
        this.tier = tier;
        int uiWidth = Math.max(PATTERNS_PER_ROW * 18 + 16, 106);
        // UI高度)」——**本机没有 FancyMachineUIWidget 构造器字节码，这一条未证实 ✗**，先用它当假设），
        // ⇒ 每页行数必须按**本机容量**夹取 ✓（MV → 8 行 = 128 ✓；超级 → 仍 10 行 = 160 ✓）
        int capRows = Math.max(1, Math.min(ROWS_PER_PAGE, Math.max(1, slots / PATTERNS_PER_ROW)));
        int perPage = PATTERNS_PER_ROW * capRows;
        int uiHeight = capRows * 18 + 36 + UI_HEIGHT_EXTRA;
        initLazyCapacity();
        this.paginationUIManager = new PaginationUIManager(
            PATTERNS_PER_ROW,
            capRows,
            Math.max(1, slots / perPage),
            uiWidth,
            uiHeight,
            this::onPatternChange,
            i -> i >= 0 && i < cacheRecipe.length && cacheRecipe[i],
            getPatternInventory()
        );
    }

    public int getMachineTier() {
        return tier;
    }

    public static int pagesForTier(int tier) {
        int t = Math.max(MIN_TIER, Math.min(MAX_TIER, tier));
        int pages = (t <= 3) ? (t - 1) : (4 + (t - 4));
        return Math.min(MAX_PAGES, pages);
    }

    public static int slotsForTier(int tier) {
        return pagesForTier(tier) * CAPACITY_PER_PAGE;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        getMainNode().setExposedOnSides(EnumSet.allOf(Direction.class));
        updateSubscription();
        installPendingOutputTicker();
        this.autoSwitchSubscription = subscribeServerTick(this::autoSwitchTick);
    }

    @Override
    public void onSyncChanged(IRef ref, boolean isClient) {
        if (!isClient) {
            return;
        }
        String field = ref.getKey().getName();
        boolean controllerField = "controllerPositions".equals(field);
        boolean early = this.clientRebakeLeft > 0;
        if (!early && !controllerField) {
            return;
        }
        if (early) {
            this.clientRebakeLeft--;
        }
        if (this.clientSyncDiagLeft > 0) {
            this.clientSyncDiagLeft--;
        }
        scheduleRenderUpdate();
    }

    @Override
    public void onRotated(Direction oldFacing, Direction newFacing) {
        super.onRotated(oldFacing, newFacing);
        getMainNode().setExposedOnSides(EnumSet.allOf(Direction.class));
    }

    @Override
    public void onMachineRemoved() {
        super.onMachineRemoved();
        invalidateCatalystCaches();
        getMainNode().destroy();
    }

    private IRecipeLogicMachine cachedTypesController;
    private GTRecipeType[] cachedTypesSource;
    private List<GTRecipeType> cachedTypes = List.of();

    public List<GTRecipeType> getAvailableRecipeTypes() {
        IRecipeLogicMachine controller = firstRecipeLogicController();
        if (controller == null) {
            cachedTypesController = null;
            cachedTypesSource = null;
            cachedTypes = List.of();
            return cachedTypes;
        }
        GTRecipeType[] types = controller.getRecipeTypes();
        if (controller == cachedTypesController && types == cachedTypesSource) {
            return cachedTypes;
        }
        cachedTypesController = controller;
        cachedTypesSource = types;
        cachedTypes = types == null ? List.of() : Arrays.asList(types);
        return cachedTypes;
    }

    private IRecipeLogicMachine firstRecipeLogicController() {
        for (var controller : getControllers()) {
            if (controller instanceof IRecipeLogicMachine logicMachine) {
                return logicMachine;
            }
        }
        return null;
    }

    public int getActiveRecipeTypeIndex() {
        return activeRecipeTypeIndex;
    }

    public void setActiveRecipeTypeIndex(int index) {
        this.activeRecipeTypeIndex = index;
    }

    public GTRecipeType getActiveRecipeType() {
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (activeRecipeTypeIndex >= 0 && activeRecipeTypeIndex < types.size()) {
            return types.get(activeRecipeTypeIndex);
        }
        return types.isEmpty() ? null : types.get(0);
    }

    public void cycleRecipeType(boolean forward) {
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (types.isEmpty()) {
            return;
        }
        int size = types.size();
        // 游标越界（换控制器导致类型表变短）时先从机器实际模式起算，避免拨出界
        int base = modeCursorIndex >= 0 && modeCursorIndex < size ? modeCursorIndex : activeRecipeTypeIndex;
        setRecipeType(forward ? (base + 1) % size : (base - 1 + size) % size);
    }

    public void setRecipeType(int index) {
        if (index >= 0 && index < getAvailableRecipeTypes().size()) {
            this.modeCursorIndex = index;
            this.modeCursorTouched = true;
            rememberBoundModeType();
            requestControllerMode(index);
        }
    }

    private void requestControllerMode(int index) {
        if (isRemote()) {
            return;
        }
        IRecipeLogicMachine controller = firstRecipeLogicController();
        if (controller == null) {
            return;
        }
        if (SupbMutableMachineCompat.suppressesModeSwitch(controller)) {
            return;
        }
        RecipeLogic logic = controller.getRecipeLogic();
        if (logic != null && controllerCannotSwitchNow(logic)) {
            this.pendingManualModeIndex = index;
            return;
        }
        applyControllerMode(index);
        this.pendingManualModeIndex = -1;
    }

    private void applyControllerMode(int index) {
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (index < 0 || index >= types.size()) {
            return;
        }
        IRecipeLogicMachine controller = firstRecipeLogicController();
        if (controller == null) {
            return;
        }
        if (SupbMutableMachineCompat.suppressesModeSwitch(controller)) {
            return;
        }
        int previous = controller.getActiveRecipeType();
        if (previous == index) {
            this.activeRecipeTypeIndex = index;
            return;
        }
        if (hasRunningEngineBatches(controller.getRecipeLogic())) {
            return;
        }
        controller.setActiveRecipeType(index);
        // 只切类型不够：GT 的 RecipeLogic 会优先继续跑 lastRecipe，必须 reset 掉才会按新模式重新搜
        RecipeLogic logic = controller.getRecipeLogic();
        if (logic != null) {
            if (logic instanceof ILockRecipe lockRecipe) {
                lockRecipe.setLock(false);
                lockRecipe.setLockRecipe(null);
            }
            logic.resetRecipeLogic();
        }
        clearRecipeCacheForMode(previous);
        clearRecipeCacheForMode(index);
        this.activeRecipeTypeIndex = index;
    }

    private static boolean hasRunningEngineBatches(RecipeLogic logic) {
        return logic instanceof ThreadedRecipeLogic threaded && threaded.runningBatchCount() > 0;
    }

    private static boolean controllerCannotSwitchNow(RecipeLogic logic) {
        return logic != null && (logic.isWorking() || hasRunningEngineBatches(logic));
    }

    private static boolean isEngineManagedHost(IRecipeLogicMachine controller) {
        if (controller == null || !GTLModularConfig.isEngineHostSkipModeSwitchEnabled()) {
            return false;
        }
        if (!(controller.getRecipeLogic() instanceof IThreadBatchLogic)) {
            return false;
        }
        if (controller instanceof MoltenModuleMachineBase module && !module.engineActive()) {
            return false;
        }
        return true;
    }

    public int getModeCursorIndex() {
        return modeCursorIndex;
    }

    public void applyModeCursorLocally(int index) {
        if (index >= 0 && index < getAvailableRecipeTypes().size()) {
            this.modeCursorIndex = index;
            this.modeCursorTouched = true;
        }
    }

    // ---------- 绑定模式持久化（gtlmodular$bound_mode_type）----------

    private void rememberBoundModeType() {
        if (isRemote()) {
            return; // 服务端持久化字段：客户端不参与
        }
        if (!modeCursorTouched) {
            return;
        }
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (modeCursorIndex < 0 || modeCursorIndex >= types.size()) {
            return;
        }
        GTRecipeType type = types.get(modeCursorIndex);
        if (type == null || type.registryName == null) {
            return;
        }
        if (!type.registryName.equals(boundModeType)) {
            this.boundModeType = type.registryName;
            markDirty();
        }
        this.boundModePendingResolve = false;
    }

    private void applyBoundModeTypeIfPossible() {
        if (boundModeType == null || !boundModePendingResolve) {
            return;
        }
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (types.isEmpty()) {
            return;
        }
        for (int i = 0; i < types.size(); i++) {
            GTRecipeType type = types.get(i);
            if (type != null && boundModeType.equals(type.registryName)) {
                this.modeCursorIndex = i;
                this.modeCursorTouched = true;
                this.boundModePendingResolve = false;
                return;
            }
        }
        this.boundModePendingResolve = false;
    }

    boolean isModePinnedForAutoRotation() {
        return this.boundModeType != null || this.modeCursorTouched;
    }

    private static boolean isModePinnedSibling(IMultiPart part) {
        if (part instanceof MoltenPatternAssemblyPartMachine molten) {
            return molten.isModePinnedForAutoRotation();
        }
        return false;
    }

    private void autoBindModeIfUnbound() {
        if (this.boundModePendingResolve) {
            return;
        }
        if (this.naming.lockedName != null && !this.naming.lockedName.isEmpty()) {
            return;
        }
        if (isRemote()) {
            return; // 服务端持久化状态：客户端不参与
        }
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (types.isEmpty()) {
            return;
        }
        IRecipeLogicMachine controller = firstRecipeLogicController();
        if (controller == null) {
            return;
        }
        boolean ownMultiMode = controller instanceof NyarlathotepsTentacleMachine && types.size() > 1;
        if (!ownMultiMode) {
            if (SupbMutableMachineCompat.suppressesModeSwitch(controller)) {
                return;
            }
            if (
                EnhancedcoreIvModeCompat.suppressesModeSwitch(
                    controller, getLevel() == null ? 0L : getLevel().getGameTime()
                )
            ) {
                return;
            }
        }
        if (!(controller instanceof MultiblockControllerMachine host)) {
            return;
        }
        List<IMultiPart> peers = new ArrayList<>();
        peers.add(this);
        try {
            List<IMultiPart> parts = host.getParts();
            if (parts == null) {
                return;
            }
            for (IMultiPart part : parts) {
                if (part == this) {
                    continue;
                }
                if (part instanceof MoltenPatternAssemblyPartMachine) {
                    peers.add(part);
                }
            }
        } catch (RuntimeException ignored) {
            return;
        }
        peers.sort(
            (a, b) -> {
                BlockPos pa = a.self().getPos(), pb = b.self().getPos();
                int c = Integer.compare(pa.getX(), pb.getX());
                if (c != 0) return c;
                c = Integer.compare(pa.getY(), pb.getY());
                return c != 0 ? c : Integer.compare(pa.getZ(), pb.getZ());
            }
        );
        int myIndex = peers.indexOf(this);
        if (myIndex < 0) {
            return;
        }
        int idx = myIndex % types.size();
        GTRecipeType type = types.get(idx);
        if (type == null || type.registryName == null) {
            return;
        }
        if (type.registryName.equals(this.boundModeType) && this.modeCursorIndex == idx) {
            return;
        }
        this.modeCursorIndex = idx;
        this.modeCursorTouched = true;
        this.boundModeType = type.registryName;
        this.boundModePendingResolve = false;
        markDirty();
        syncCustomNameToMode(idx); // 立刻按"本总成负责的模式"起名（幂等，重复调用无害）
    }

    @Override
    protected void onPatternChange(int index) {
        clearAutoCircuit(index);
        patternTableVersion++;
        catalystResolveBackoff.remove(index);
        // AE 推送落地都会经过它；先增长可避免父类在该下标上读写越界。
        ensureCapacityForSlot(index);
        refundWideStorageToBuffer(index);
        super.onPatternChange(index);
        refreshSlotPatternMirror(index);
        if (archiveBulkPatternWrite) {
            clearSlotTypeCache(index);
            return;
        }
        // 槽里的样板换了 → 重新识别它的配方类型，并让换算缓存失效
        clearSlotTypeCache(index);
        invalidateRewriteCache();
        // ① 它是**幂等**的防御性置位 —— 万一将来的 gtlcore 版本删掉那处（旧版本就曾是那样），
        markPatternTableStale("界面/槽变化#" + (index + 1));
        boolean suppliedChanged = setCatalystSupplied(index, false);
        if (clearCatalystMarkers(index) || suppliedChanged) {
            noteCatalystSupplyChanged();
        }
        queueCatalystWarm(index);
    }

    private void markPatternTableStale(String source) {
        try {
            if (isRemote()) {
                return;
            }
            this.needPatternSync = true;
            if (this.patternSyncMarkLogLeft > 0) {
                this.patternSyncMarkLogLeft--;
            }
        } catch (Throwable ignored) {}
    }

    private int slotCount() {
        ItemStackTransfer inventory = getPatternInventory();
        return inventory == null ? 0 : inventory.getSlots();
    }

    private final Map<Integer, IPatternDetails> slotPatternMirror = new HashMap<>();

    private void refreshSlotPatternMirror(int index) {
        try {
            if (index < 0) {
                return;
            }
            ItemStack stack = null;
            var inv = getPatternInventory();
            if (inv != null && index < inv.getSlots()) {
                stack = inv.getStackInSlot(index);
            }
            if (stack == null || stack.isEmpty()) {
                slotPatternMirror.remove(index);
                return;
            }
            Level lv = getLevel();
            IPatternDetails decoded = PatternDetailsHelper.decodePattern(stack, lv);
            if (decoded == null) {
                slotPatternMirror.remove(index);
            } else {
                slotPatternMirror.put(index, decoded);
            }
        } catch (Throwable ignored) {}
    }

    public int slotOwning(GTRecipe recipe) {
        if (recipe == null) {
            return -1;
        }
        for (Map.Entry<Integer, IPatternDetails> e : slotPatternMirror.entrySet()) {
            try {
                if (patternIdentityMatches(recipe, e.getValue())) {
                    return e.getKey();
                }
            } catch (Throwable ignored) {}
        }
        return -1;
    }

    public int[] activePatternSlotsForIsolation() {
        try {
            return slotPatternMirror.keySet().stream().mapToInt(Integer::intValue).toArray();
        } catch (Throwable ignored) {
            return new int[0];
        }
    }

    public static boolean BLEND_WITH_CASING = false;

    @Override
    public BlockState getBlockAppearance(
        BlockState state,
        BlockAndTintGetter level,
        BlockPos pos,
        Direction side,
        BlockState sourceState,
        BlockPos sourcePos
    ) {
        return super.getBlockAppearance(state, level, pos, side, sourceState, sourcePos);
    }

    private void ensureSlotRecipeTypeArray() {
        int slots = slotCount();
        if (slotRecipeType == null || slotRecipeType.length != slots) {
            int[] fresh = new int[slots];
            Arrays.fill(fresh, -1);
            slotRecipeType = fresh;
        }
        // 这里必须独立补建（不能只在 slotRecipeType 重建时一起建，否则读档后第一轮扣料就 NPE）。
        if (slotTypeCandidates == null || slotTypeCandidates.length != slots) {
            slotTypeCandidates = new long[slots];
        }
        if (slotTypeRetryAt == null || slotTypeRetryAt.length != slots) {
            slotTypeRetryAt = new long[slots];
        }
    }

    private static final int TYPE_NOT_TRIED = -1;
    private static final int TYPE_UNKNOWN = -2;

    /** 一次识别失败后，隔多久再试（tick）；按槽号加点抖动，避免全仓同时重扫。 */
    private static final int TYPE_UNKNOWN_RETRY_TICKS = 200;

    private static final int TYPE_UNKNOWN_RETRY_JITTER = 20;

    private static final int SLOT_TYPE_CACHE_VERSION = 2;

    private int recipeTypeOfSlot(int slot) {
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (types.isEmpty() || slot < 0) {
            return -1;
        }
        int manual = manualTypeIndexOf(slot, types);
        if (manual >= 0) {
            noteSlotCandidates(slot, manual < Long.SIZE - 1 ? (1L << manual) : 0L);
            return manual;
        }
        ensureSlotRecipeTypeArray();
        if (slot >= slotRecipeType.length) {
            return -1;
        }
        int cached = slotRecipeType[slot];
        if (cached >= 0 && cached < types.size()) {
            return cached;
        }
        Level level = getLevel();
        long now = level == null ? 0L : level.getGameTime();
        if (cached == TYPE_UNKNOWN && now < slotTypeRetryAt[slot]) {
            return -1;
        }
        int detected = detectRecipeType(slot, types);
        if (detected >= 0) {
            slotRecipeType[slot] = detected;
            slotTypeRetryAt[slot] = 0L;
            noteSlotCandidates(slot, detected < Long.SIZE - 1 ? (1L << detected) : 0L);
        } else {
            // 旧口径：一次失败缓存 -2 后永不重算 ⇒ 配方表晚到 / 样板 NBT 后补的槽永远"少一条配方"。
            slotRecipeType[slot] = TYPE_UNKNOWN;
            slotTypeRetryAt[slot] = now + TYPE_UNKNOWN_RETRY_TICKS + (slot % 9) * TYPE_UNKNOWN_RETRY_JITTER;
        }
        return detected;
    }

    private int hostActiveTypeIndex(List<GTRecipeType> types) {
        IRecipeLogicMachine controller = firstRecipeLogicController();
        if (controller == null || types.isEmpty()) {
            return -1;
        }
        int active = controller.getActiveRecipeType();
        return active >= 0 && active < types.size() ? active : -1;
    }

    private long slotCandidateMask(int slot) {
        ensureSlotRecipeTypeArray();
        if (slot < 0 || slot >= slotTypeCandidates.length) {
            return 0L;
        }
        long mask = slotTypeCandidates[slot];
        if (mask != 0L) {
            return mask;
        }
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (types.isEmpty()) {
            return 0L;
        }
        int recovered = manualTypeIndexOf(slot, types);
        if (recovered < 0 && slot < slotRecipeType.length) {
            int cached = slotRecipeType[slot];
            if (cached >= 0 && cached < types.size()) {
                recovered = cached;
            }
        }
        if (recovered >= 0 && recovered < Long.SIZE - 1) {
            mask = 1L << recovered;
            slotTypeCandidates[slot] = mask;
        }
        return mask;
    }

    private void clearSlotTypeCache(int slot) {
        if (slot < 0) {
            return;
        }
        if (slotRecipeType != null && slot < slotRecipeType.length) {
            slotRecipeType[slot] = TYPE_NOT_TRIED;
        }
        if (slotTypeCandidates != null && slot < slotTypeCandidates.length) {
            slotTypeCandidates[slot] = 0L;
        }
        if (slotTypeRetryAt != null && slot < slotTypeRetryAt.length) {
            slotTypeRetryAt[slot] = 0L;
        }
    }

    private static long typeBit(List<GTRecipeType> types, GTRecipeType type) {
        if (type == null) {
            return 0L;
        }
        for (int i = 0; i < types.size() && i < Long.SIZE - 1; i++) {
            if (types.get(i) == type) {
                return 1L << i;
            }
        }
        return 0L;
    }

    private static int[] declaredTypeIndices(ItemStack stack, List<GTRecipeType> types) {
        if (stack.isEmpty() || types.isEmpty()) {
            return EMPTY_TYPE_INDICES;
        }
        if (tagBoolean(stack, TAG_SHANHAI_RECIPE_TYPE_AUTHORITATIVE)) {
            String authoritative = tagString(stack, TAG_SHANHAI_RECIPE_TYPE);
            int index = indexOfTypeId(types, authoritative);
            return index >= 0 ? new int[] { index } : EMPTY_TYPE_INDICES;
        }
        Set<ResourceLocation> ids = null;
        try {
            ids = PatternQuickUploadMetadata.readRecipeTypeIds(stack);
        } catch (Throwable ignored) {}
        if (ids != null && !ids.isEmpty()) {
            IntArrayList out = new IntArrayList();
            for (int i = 0; i < types.size(); i++) {
                GTRecipeType type = types.get(i);
                if (type != null && type.registryName != null && ids.contains(type.registryName)) {
                    out.add(i);
                }
            }
            if (!out.isEmpty()) {
                return out.toIntArray();
            }
        }
        int plain = indexOfTypeId(types, tagString(stack, TAG_SHANHAI_RECIPE_TYPE));
        return plain >= 0 ? new int[] { plain } : EMPTY_TYPE_INDICES;
    }

    private static final String TAG_SHANHAI_RECIPE_TYPE = "gt_shanhai_recipe_type";
    private static final String TAG_SHANHAI_RECIPE_TYPE_AUTHORITATIVE = "gt_shanhai_recipe_type_authoritative";
    private static final String TAG_SHANHAI_RECIPE_ID = "gt_shanhai_recipe_id";

    private static boolean tagBoolean(ItemStack stack, String key) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(key);
    }

    private static String tagString(ItemStack stack, String key) {
        CompoundTag tag = stack.getTag();
        return tag == null ? "" : tag.getString(key);
    }

    private static int indexOfTypeId(List<GTRecipeType> types, String id) {
        String wanted = canonicalTypeId(id);
        if (wanted.isEmpty()) {
            return -1;
        }
        for (int i = 0; i < types.size(); i++) {
            GTRecipeType type = types.get(i);
            if (
                type != null && type.registryName != null &&
                    canonicalTypeId(type.registryName.toString()).equals(wanted)
            ) {
                return i;
            }
        }
        return -1;
    }

    private static String canonicalTypeId(String id) {
        if (id == null) {
            return "";
        }
        String value = id.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "minecraft:smelting", "smelting" -> "gtceu:electric_furnace";
            case "gtceu:matter_exoticizer" -> "gtceu:matter_exotic";
            default -> value;
        };
    }

    private static GTRecipe recipeById(Level level, String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) {
            return null;
        }
        return level.getRecipeManager()
            .byKey(rl)
            .filter(recipe -> recipe instanceof GTRecipe)
            .map(recipe -> (GTRecipe) recipe)
            .orElse(null);
    }

    private void writeDetectedTypeNbt(int slot, int typeIndex, GTRecipe recipe) {
        if (isRemote() || typeIndex < 0) {
            return;
        }
        ItemStackTransfer inventory = getPatternInventory();
        if (inventory == null || slot < 0 || slot >= inventory.getSlots()) {
            return;
        }
        ItemStack stack = inventory.getStackInSlot(slot);
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (tagBoolean(stack, TAG_SHANHAI_RECIPE_TYPE_AUTHORITATIVE)) {
            return;
        }
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (typeIndex >= types.size()) {
            return;
        }
        GTRecipeType type = types.get(typeIndex);
        if (type == null || type.registryName == null) {
            return;
        }
        try {
            Set<ResourceLocation> ids = PatternQuickUploadMetadata.readRecipeTypeIds(stack);
            if (ids == null || !ids.contains(type.registryName)) {
                PatternQuickUploadMetadata.writeRecipeTypeId(stack, type.registryName);
            }
        } catch (Throwable ignored) {}
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(TAG_SHANHAI_RECIPE_TYPE, type.registryName.toString());
        tag.putBoolean(TAG_SHANHAI_RECIPE_TYPE_AUTHORITATIVE, true);
        if (recipe != null && recipe.getId() != null) {
            tag.putString(TAG_SHANHAI_RECIPE_ID, recipe.getId().toString());
        }
        markPatternTableStale("身份NBT写入#" + (slot + 1));
    }

    private static final int[] EMPTY_TYPE_INDICES = new int[0];

    private int manualTypeIndexOf(int slot, List<GTRecipeType> types) {
        ResourceLocation id = manualSlotTypes.get(slot);
        if (id == null) {
            return -1;
        }
        for (int i = 0; i < types.size(); i++) {
            GTRecipeType type = types.get(i);
            if (type != null && id.equals(type.registryName)) {
                return i;
            }
        }
        return -1;
    }

    public int getManualAssignSlot() {
        return manualAssignSlot;
    }

    public void setManualAssignSlot(int slot) {
        this.manualAssignSlot = Math.max(1, Math.min(getCatalystSlotCount(), slot));
        refreshManualAssignDisplay();
    }

    public String getManualAssignTypeId() {
        return manualAssignTypeId;
    }

    private void refreshManualAssignDisplay() {
        if (isRemote()) {
            return;
        }
        ResourceLocation id = manualSlotTypes.get(manualAssignSlot - 1);
        this.manualAssignTypeId = id == null ? "" : id.toString();
    }

    public void assignManualType(int slotNumber, boolean clear) {
        List<GTRecipeType> types = getAvailableRecipeTypes();
        int slot = slotNumber - 1;
        if (slot < 0 || slot >= slotCount()) {
            return;
        }
        if (clear) {
            manualSlotTypes.remove(slot);
        } else {
            if (types.isEmpty()) {
                return;
            }
            int index = Math.max(0, Math.min(types.size() - 1, modeCursorIndex));
            GTRecipeType type = types.get(index);
            if (type == null || type.registryName == null) {
                return;
            }
            manualSlotTypes.put(slot, type.registryName);
        }
        clearSlotTypeCache(slot);
        clearSlotRecipeCache(slot);

        autoSwitchBlockedUntil.clear();
        refreshManualAssignDisplay();
        rememberBoundModeType();
        syncCustomNameToMode(modeCursorIndex);
    }

    private boolean clearSlotRecipeCache(int slot) {
        try {
            if (slot < 0 || slot >= getInternalSlotCount()) {
                return false;
            }
            boolean hadCached = hasRecipeCacheInSlot(slot);
            removeSlotFromGTRecipeCache(slot);
            return hadCached;
        } catch (Throwable failure) {

            return false;
        }
    }

    private void clearRecipeCacheForMode(int modeIndex) {
        try {
            if (modeIndex < 0) {
                return;
            }
            ItemStackTransfer inventory = getPatternInventory();
            if (inventory == null) {
                return;
            }
            ensureSlotRecipeTypeArray();
            int slots = Math.min(inventory.getSlots(), slotRecipeType.length);
            for (int slot = 0; slot < slots; slot++) {
                if (inventory.getStackInSlot(slot).isEmpty()) {
                    continue;
                }
                if (recipeTypeOfSlot(slot) != modeIndex) {
                    continue;
                }
                clearSlotRecipeCache(slot);
            }

        } catch (Throwable failure) {

        }
    }

    private boolean hasSlotWaitingStock(int slot) {
        try {
            var internal = getInternalSlot(slot);
            if (internal == null) {
                return false;
            }
            return !internal.getItemStackInputMap().isEmpty() || !internal.getFluidStackInputMap().isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void syncCustomNameToMode(int modeIndexHint) {
        try {
            BufferAutoNaming.tick(this, naming, namingContext(modeIndexHint));
        } catch (RuntimeException | Error ignored) {}
    }

    private BufferAutoNaming.Context namingContext(int modeIndexHint) {
        return new BufferAutoNaming.Context(
            getAvailableRecipeTypes(),
            firstRecipeLogicController(),
            this.modeCursorTouched,
            this.modeCursorIndex,
            this.boundModePendingResolve,
            enableActiveCustomNaming,
            modeIndexHint
        );
    }

    public void onPlayerConfirmedCustomName(String name) {
        try {
            BufferAutoNaming.onManualRename(
                this, naming, namingContext(this.activeRecipeTypeIndex), name
            );
        } catch (RuntimeException | Error ignored) {}
    }

    public boolean hasManualType(int slot) {
        return manualSlotTypes.containsKey(slot);
    }

    private int detectRecipeType(int slot, List<GTRecipeType> types) {
        // 必须在入口先清空。否则本方法那几条前置早退（level/仓读不到、空槽、解析失败、异常）
        // ⇒ 会**跨槽误喂**一条别的槽的配方 ✗（这是绝不允许的）。
        this.lastMatchedSlotRecipe = null;
        Level level = getLevel();
        ItemStackTransfer inventory = getPatternInventory();
        if (level == null || inventory == null || slot >= inventory.getSlots()) {
            return -1;
        }
        ItemStack stack = inventory.getStackInSlot(slot);
        if (stack.isEmpty()) {
            return -1;
        }
        IPatternDetails pattern;
        try {
            pattern = getRealPatternHelper()
                .processPatternWithCircuit(
                    stack, count -> {}, level, IDENTITY_KEEP_ALL_OUTPUTS
                );
        } catch (Throwable ignored) {
            return -1;
        }
        if (pattern == null) {
            return -1;
        }
        int[] declared = declaredTypeIndices(stack, types);
        long declaredMask = 0L;
        for (int declaredIndex : declared) {
            if (declaredIndex >= 0 && declaredIndex < Long.SIZE - 1) {
                declaredMask |= 1L << declaredIndex;
            }
        }
        if (declared.length == 1) {
            int only = declared[0];
            if (only >= 0 && only < types.size()) {
                this.lastMatchedSlotRecipe = uniqueIdentityRecipe(types.get(only), pattern, level);
                noteSlotCandidates(slot, 1L << only);
                supplyResolvedRecipeToMachine(slot, only);
                return only;
            }
        }
        String pinnedId = tagString(stack, TAG_SHANHAI_RECIPE_ID);
        if (!pinnedId.isEmpty()) {
            GTRecipe pinned = recipeById(level, pinnedId);
            if (pinned != null && pinned.recipeType != null) {
                int pinnedIndex = typeIndexOfRecipeType(types, pinned.recipeType);
                if (pinnedIndex >= 0) {
                    this.lastMatchedSlotRecipe = pinned;
                    noteSlotCandidates(slot, 1L << pinnedIndex);
                    supplyResolvedRecipeToMachine(slot, pinnedIndex);
                    writeDetectedTypeNbt(slot, pinnedIndex, pinned);
                    return pinnedIndex;
                }
            }
        }
        int withoutHost = scanTypesForMatch(types, pattern, level, true, declaredMask);
        if (withoutHost != MATCH_NONE) {
            int resolvedFirst = resolveAmbiguousTypeFromSlotCache(slot, types, withoutHost, pattern);
            noteSlotCandidates(
                slot, resolvedFirst >= 0 ? (1L << resolvedFirst) : lastScanCandidateMask
            );
            supplyResolvedRecipeToMachine(slot, resolvedFirst);
            if (resolvedFirst >= 0) {
                writeDetectedTypeNbt(slot, resolvedFirst, lastMatchedSlotRecipe);
            }
            return resolvedFirst;
        }
        int hostTableOnly = scanTypesForMatch(types, pattern, level, false, declaredMask);
        int resolvedSecond = resolveAmbiguousTypeFromSlotCache(slot, types, hostTableOnly, pattern);
        noteSlotCandidates(
            slot, resolvedSecond >= 0 ? (1L << resolvedSecond) : lastScanCandidateMask
        );
        supplyResolvedRecipeToMachine(slot, resolvedSecond);
        if (resolvedSecond >= 0) {
            writeDetectedTypeNbt(slot, resolvedSecond, lastMatchedSlotRecipe);
        }
        return resolvedSecond;
    }

    private void noteSlotCandidates(int slot, long mask) {
        try {
            ensureSlotRecipeTypeArray();
            if (slot >= 0 && slot < slotTypeCandidates.length) {
                slotTypeCandidates[slot] = mask;
            }
        } catch (Throwable ignored) {}
    }

    private static GTRecipe uniqueIdentityRecipe(
        GTRecipeType type, IPatternDetails pattern, Level level
    ) {
        if (type == null || pattern == null || level == null) {
            return null;
        }
        GTRecipe unique = null;
        for (GTRecipe recipe : level.getRecipeManager().getAllRecipesFor(type)) {
            if (patternIdentityMatches(recipe, pattern)) {
                if (unique != null) {
                    return null;
                }
                unique = recipe;
            }
        }
        return unique;
    }

    private static final int MATCH_NONE = -2;

    private long lastScanCandidateMask;

    private long multiTypeProbeTick = Long.MIN_VALUE;
    private boolean multiTypeProbeValue;

    private boolean hostSearchesAllRecipeTypes() {
        Level level = getLevel();
        long now = level == null ? 0L : level.getGameTime();
        if (now == multiTypeProbeTick) {
            return multiTypeProbeValue;
        }
        boolean value = false;
        try {
            IRecipeLogicMachine controller = firstRecipeLogicController();
            if (controller instanceof MultiTypeLookupHost host && host.searchesAllRecipeTypes()) {
                value = true;
            } else if (controller != null && controller.getRecipeLogic() instanceof GTLAddMultipleTypeRecipesLogic) {
                value = true;
            }
        } catch (Throwable ignored) {
            value = false;
        }
        multiTypeProbeTick = now;
        multiTypeProbeValue = value;
        return value;
    }

    private int scanTypesForMatch(
        List<GTRecipeType> types,
        IPatternDetails pattern,
        Level level,
        boolean skipHostTable,
        long allowedMask
    ) {
        this.lastMatchedSlotRecipe = null;
        this.lastScanCandidateMask = 0L;
        int matched = MATCH_NONE;
        GTRecipe firstMatchedRecipe = null;
        int hostIndex = HostTableRule.indexIn(types);
        for (int i = 0; i < types.size(); i++) {
            GTRecipeType type = types.get(i);
            if (type == null) {
                continue;
            }
            if (allowedMask != 0L && i < Long.SIZE - 1 && (allowedMask & (1L << i)) == 0L) {
                continue;
            }
            boolean isHostTable = HostTableRule.isHost(hostIndex, i);
            if (isHostTable == skipHostTable) {
                continue;
            }
            for (GTRecipe recipe : level.getRecipeManager().getAllRecipesFor(type)) {
                if (patternIdentityMatches(recipe, pattern)) {
                    if (i < Long.SIZE - 1) {
                        this.lastScanCandidateMask |= 1L << i;
                    }
                    if (matched == MATCH_NONE) {
                        matched = i;
                        firstMatchedRecipe = recipe;
                    } else if (matched != i) {
                        matched = -1;
                    }
                    break;
                }
            }
        }
        if (matched >= 0) {
            this.lastMatchedSlotRecipe = firstMatchedRecipe;
        }
        return matched;
    }

    public static final boolean AMBIGUITY_USE_SLOT_CACHED_RECIPE = true;

    private static final int AMBIGUOUS_NOTE_LIMIT = 64;

    private final Set<Integer> ambiguousSlotNotes = new HashSet<>();

    private int resolveAmbiguousTypeFromSlotCache(
        int slot, List<GTRecipeType> types, int detected, IPatternDetails pattern
    ) {
        if (detected != -1) {
            return detected;
        }
        if (!AMBIGUITY_USE_SLOT_CACHED_RECIPE) {
            return detected;
        }
        GTRecipe cached = slotCachedRecipe(slot, pattern);
        if (cached == null) {
            // 前提：当前宿主模式本身就在这次扫描的候选集里（lastScanCandidateMask），否则不猜、照旧告警。
            int hostMode = hostActiveTypeIndex(types);
            if (hostMode >= 0 && hostMode < Long.SIZE - 1 && (lastScanCandidateMask & (1L << hostMode)) != 0L) {

                return hostMode;
            }
            noteAmbiguousSlotType(slot); // 仍无法定位 ⇒ 保持 -1，但**必须有可见告警**
            return -1;
        }
        int index = typeIndexOfRecipeType(types, cached.recipeType);
        if (index < 0) {
            this.lastMatchedSlotRecipe = cached;
            noteAmbiguousSlotType(slot);
            return -1;
        }
        this.lastMatchedSlotRecipe = cached;
        return index;
    }

    private void noteAmbiguousSlotType(int slot) {
        try {
            if (ambiguousSlotNotes.size() >= AMBIGUOUS_NOTE_LIMIT) {
                return;
            }
            if (!ambiguousSlotNotes.add(slot)) {
                return;
            }

        } catch (Throwable ignored) {}
    }

    public static boolean DIRECT_SLOT_RECIPE_SUPPLY = true;

    private GTRecipe lastMatchedSlotRecipe;

    public static final boolean DIRECT_SLOT_RECIPE_SUPPLY_REQUIRES_TYPE_INDEX = false;

    private void supplyResolvedRecipeToMachine(int slot, int detectedTypeIndex) {
        GTRecipe recipe = this.lastMatchedSlotRecipe;
        if (recipe == null || isRemote()) {
            return;
        }
        applyRecipeCircuitIfNeeded(slot, recipe);
        if (!DIRECT_SLOT_RECIPE_SUPPLY) {
            return;
        }
        if (DIRECT_SLOT_RECIPE_SUPPLY_REQUIRES_TYPE_INDEX && detectedTypeIndex < 0) {
            return; // ①（回退口径）没识别出唯一类型（含歧义 -1）⇒ 不直供
        }
        try {
            if (getMETrait().hasCacheInSlot(slot)) {
                return;
            }
            getMETrait().setSlotCacheRecipe(slot, recipe);
        } catch (Throwable ignored) {}
    }

    public static final boolean LOCK_TYPE_FROM_SLOT_RECIPE_CACHE = true;

    private GTRecipe slotCachedRecipe(int slot, IPatternDetails patternOrNull) {
        try {
            if (slot < 0) {
                return null;
            }
            Int2ReferenceMap<ObjectSet<GTRecipe>> cache = getMETrait().getSlot2RecipesCache();
            if (cache == null) {
                return null;
            }
            ObjectSet<GTRecipe> cached = cache.get(slot);
            if (cached == null || cached.isEmpty()) {
                return null;
            }
            GTRecipe unique = null;
            for (GTRecipe recipe : cached) {
                if (recipe == null || recipe.recipeType == null) {
                    continue;
                }
                if (patternOrNull != null && !patternIdentityMatches(recipe, patternOrNull)) {
                    continue;
                }
                if (unique == null) {
                    unique = recipe;
                } else if (unique.recipeType != recipe.recipeType) {
                    return null;
                }
            }
            return unique;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int typeIndexOfRecipeType(List<GTRecipeType> types, GTRecipeType recipeType) {
        if (types == null || recipeType == null) {
            return -1;
        }
        for (int i = 0; i < types.size(); i++) {
            if (types.get(i) == recipeType) {
                return i;
            }
        }
        return -1;
    }

    private IPatternDetails decodeSlotPattern(int slot) {
        try {
            ItemStackTransfer inventory = getPatternInventory();
            Level level = getLevel();
            if (inventory == null || level == null || slot < 0 || slot >= inventory.getSlots()) {
                return null;
            }
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                return null;
            }
            return getRealPatternHelper()
                .processPatternWithCircuit(
                    stack, count -> {}, level, IDENTITY_KEEP_ALL_OUTPUTS
                );
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void lockRecipeTypeForSlot(int slot) {
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (types.size() <= 1) {
            return;
        }
        IRecipeLogicMachine lockController = firstRecipeLogicController();
        if (
            lockController != null && EnhancedcoreIvModeCompat.suppressesModeSwitch(
                lockController, getLevel() == null ? 0L : getLevel().getGameTime()
            )
        ) {
            return;
        }
        if (isEngineManagedHost(lockController)) {
            return;
        }
        if (SupbMutableMachineCompat.suppressesModeSwitch(lockController)) {
            return;
        }
        int index = recipeTypeOfSlot(slot);
        if (index < 0 && LOCK_TYPE_FROM_SLOT_RECIPE_CACHE) {
            // 于是"识别成车床 → 全变杆子"自锁。现在反查前必须用该槽自己的样板身份过滤：
            IPatternDetails slotPattern = decodeSlotPattern(slot);
            GTRecipe cachedForSlot = slotPattern == null ? null : slotCachedRecipe(slot, slotPattern);
            if (cachedForSlot != null) {
                index = typeIndexOfRecipeType(types, cachedForSlot.recipeType);
                if (index >= 0) {}
            }
        }
        if (index < 0 || index >= types.size()) {
            return;
        }
        IRecipeLogicMachine controller = firstRecipeLogicController();
        if (controller == null) {
            return;
        }
        if (controller.getActiveRecipeType() == index) {
            this.activeRecipeTypeIndex = index;
            return;
        }
        RecipeLogic logic = controller.getRecipeLogic();
        // ⇒ 必须连批次表一起看，否则一次推样板就能把整批料清没。
        if (controllerCannotSwitchNow(logic)) {
            return;
        }
        controller.setActiveRecipeType(index);
        // 只切类型不够：GT 的 RecipeLogic 会优先继续跑 lastRecipe，必须 reset 掉才会按新模式重新搜
        logic.resetRecipeLogic();
        clearSlotRecipeCache(slot);
        this.activeRecipeTypeIndex = index;
    }

    public boolean iv$isFoaEnabled() {
        return foaMode;
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
        IPatternDetails unwrapped = patternDetails instanceof PatternCatalystFilter filter ? filter.unwrap() :
            catalystFilterToOriginal.getOrDefault(patternDetails, patternDetails);
        IPatternDetails original = rewrittenToOriginal.getOrDefault(unwrapped, unwrapped);
        Integer slot = getSlotIndexForPattern(original);
        if (slot != null && slot >= 0) {
            lockRecipeTypeForSlot(slot);
            applyCatalystSupplyForPush(slot, original, inputHolder);
        }
        boolean pushedOk = super.pushPattern(original, inputHolder);
        if (pushedOk) {
            IRecipeLogicMachine ctrl = firstRecipeLogicController();
            if (ctrl != null && ctrl.getRecipeLogic() instanceof ThreadedRecipeLogic threaded) {
                threaded.pokeScan();
            }
        }
        return pushedOk;
    }

    private void autoSwitchTick() {
        try {
            autoSwitchTickInner();
        } catch (Throwable failure) {
            GTLModular.LOGGER.warn("[gtlmodular] 样板总成自动切换失败", failure);
        }
    }

    private void autoSwitchTickInner() {
        if (isRemote()) {
            return;
        }
        backfillSlotCircuits();
        applyBoundModeTypeIfPossible();
        // types[0] 误命名一次再改回来）✓。幂等：绑过一次之后本行只有两次字段读 + 两次布尔判断（零分配）。
        autoBindModeIfUnbound();
        if (formedNudgeTicks > 0) {
            formedNudgeTicks = FormedRenderSyncNudge.tick(this, formedNudgeTicks, "猪咪");
        }
        // 这里在**每 tick 的同一个订阅**里合并消费一次（不新增订阅；`refreshPatternsNow` 自带防重入）：
        // 幂等、每 tick 最多一次，批量换样板也不会变成 O(n²)。
        if (needPatternSync) {
            needPatternSync = false;
            refreshPatternsNow();
        }
        catalystSupplyTick();
        if (archiveRescanAfterLoad) {
            archiveRescanAfterLoad = false;
            try {
                afterArchiveBulkChange();

            } catch (Throwable failure) {

            }
        }
        IRecipeLogicMachine supbController = firstRecipeLogicController();
        if (SupbMutableMachineCompat.suppressesModeSwitch(supbController)) {
            SupbMutableMachineCompat.notifyUnsupported(this, supbController);
            return;
        }
        syncCustomNameToMode(this.modeCursorIndex);
        // 否则 lockRecipeTypeForSlot / 起名 / 模式页都会用错模式（就是"车床被抢回卷板机"的另一半原因）。
        IRecipeLogicMachine controller = firstRecipeLogicController();
        if (controller != null) {
            int live = controller.getActiveRecipeType();
            if (this.activeRecipeTypeIndex != live) {
                // 否则那批槽里"上一个模式被配上过的配方"会一直留着（快路径不校验谓词）。
                clearRecipeCacheForMode(this.activeRecipeTypeIndex);
                clearRecipeCacheForMode(live);
                this.activeRecipeTypeIndex = live;
            }
            if (!this.modeCursorTouched && this.modeCursorIndex != live) {
                this.modeCursorIndex = live;
            }
        }
        if (controller != null) {
            long yieldNow = getLevel() == null ? 0L : getLevel().getGameTime();
            boolean paused = EnhancedcoreIvModeCompat.suppressesModeSwitch(controller, yieldNow);
            if (paused) {
                pendingAutoSwitchType = -1;
                pendingManualModeIndex = -1;
                activeModeBusySince = -1L;
                return;
            }
        }
        if (pendingManualModeIndex >= 0 && controller != null) {
            RecipeLogic pendingLogic = controller.getRecipeLogic();
            if (pendingLogic == null || !pendingLogic.isWorking()) {
                int pending = pendingManualModeIndex;
                pendingManualModeIndex = -1;
                applyControllerMode(pending);
                return;
            }
        }
        if (!GTLModularConfig.isAutoRecipeModeSwitchEnabled()) {
            return;
        }
        if (isEngineManagedHost(controller)) {
            return;
        }
        List<GTRecipeType> types = getAvailableRecipeTypes();
        if (types.size() <= 1) {
            return;
        }
        if (controller == null) {
            return;
        }
        RecipeLogic logic = controller.getRecipeLogic();
        if (controllerCannotSwitchNow(logic)) {
            pendingAutoSwitchType = -1;
            activeModeBusySince = -1L;
            return;
        }
        Level level = getLevel();
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        if (pendingAutoSwitchType >= 0) {
            if (now < pendingAutoSwitchDeadline) {
                return;
            }
            autoSwitchBlockedUntil.put(pendingAutoSwitchType, now + AUTO_SWITCH_BLOCK_TICKS);
            pendingAutoSwitchType = -1;
        }
        if (autoSwitchCooldown > 0) {
            autoSwitchCooldown--;
            return;
        }
        autoSwitchCooldown = AUTO_SWITCH_INTERVAL_TICKS;

        int active = controller.getActiveRecipeType();
        int target = findModeWithWaitingStock(types, active, now);
        if (target < 0 || target == active) {
            return;
        }
        controller.setActiveRecipeType(target);
        logic.resetRecipeLogic();
        clearRecipeCacheForMode(active);
        clearRecipeCacheForMode(target);
        this.activeRecipeTypeIndex = target;
        if (!this.modeCursorTouched) {
            this.modeCursorIndex = target;
        }
        syncCustomNameToMode(target);
        this.pendingAutoSwitchType = target;
        this.pendingAutoSwitchDeadline = now + AUTO_SWITCH_GRACE_TICKS;
    }

    private int findModeWithWaitingStock(List<GTRecipeType> types, int active, long now) {
        ItemStackTransfer inventory = getPatternInventory();
        if (inventory == null) {
            return -1;
        }
        ensureSlotRecipeTypeArray();
        int slots = Math.min(inventory.getSlots(), slotRecipeType.length);
        diagActivePatterns = 0;
        diagActiveStock = 0;
        diagActiveCold = 0;
        boolean hasWaitingStock = false;
        for (int slot = 0; slot < slots; slot++) {
            if (inventory.getStackInSlot(slot).isEmpty()) {
                continue;
            }
            if (recipeTypeOfSlot(slot) != active) {
                continue;
            }
            diagActivePatterns++;
            if (!hasRecipeCacheInSlot(slot)) {
                diagActiveCold++;
            }
            if (hasSlotWaitingStock(slot)) {
                diagActiveStock++;
                hasWaitingStock = true;
                break;
            }
        }
        if (hasWaitingStock) {
            activeModeBusySince = -1L;
            return -1;
        }
        if (diagActivePatterns > 0) {
            if (activeModeBusySince < 0L) {
                activeModeBusySince = now;
                return -1;
            }
            if (now - activeModeBusySince < AUTO_SWITCH_STOCKLESS_TICKS) {
                return -1;
            }
        } else {
            activeModeBusySince = -1L;
        }
        for (int slot = 0; slot < slots; slot++) {
            if (inventory.getStackInSlot(slot).isEmpty()) {
                continue;
            }
            int type = recipeTypeOfSlot(slot);
            if (type < 0 || type >= types.size() || type == active) {
                continue;
            }
            Long blocked = autoSwitchBlockedUntil.get(type);
            if (blocked != null && now < blocked) {
                continue;
            }
            if (hasSlotWaitingStock(slot)) {
                return type;
            }
        }
        return -1;
    }

    @Override
    protected MEPatternBufferRecipeHandlerTrait createRecipeHandler(IO io) {
        return new IdentityGatedRecipeHandler((MEPatternBufferPartMachine) this, io);
    }

    static final class IdentityGatedRecipeHandler extends MEPatternBufferRecipeHandlerTrait {

        IdentityGatedRecipeHandler(MEPatternBufferPartMachine machine, IO io) {
            super(machine, io);
        }

        @Override
        protected MEItemInputHandlerBase createMEItemHandler(IO io) {
            return new GatedItemHandler((MEPatternBufferPartMachine) getMachine(), io);
        }

        @Override
        protected MEFluidHandlerBase createMEFluidHandler(IO io) {
            return new GatedFluidHandler((MEPatternBufferPartMachine) getMachine(), io);
        }

        static final class GatedItemHandler extends MEItemInputHandlerBase {

            private final MoltenPatternAssemblyPartMachine machine;

            GatedItemHandler(MEPatternBufferPartMachine machine, IO io) {
                super(machine, io);
                this.machine = (MoltenPatternAssemblyPartMachine) machine;
            }

            @Override
            public boolean meHandleRecipeInner(
                GTRecipe recipe, Object2LongMap<Ingredient> left, boolean simulate, int slot
            ) {
                if (!machine.slotAllowsRecipe(slot, recipe)) {
                    return false;
                }
                return super.meHandleRecipeInner(recipe, left, simulate, slot);
            }

            @Override
            public List<Ingredient> meHandleRecipeOutputInner(
                List<Ingredient> left, boolean simulate
            ) {
                return machine.collectItemOutputs(left, simulate);
            }
        }

        static final class GatedFluidHandler extends MEFluidHandlerBase {

            private final MoltenPatternAssemblyPartMachine machine;

            GatedFluidHandler(MEPatternBufferPartMachine machine, IO io) {
                super(machine, io);
                this.machine = (MoltenPatternAssemblyPartMachine) machine;
            }

            @Override
            public boolean meHandleRecipeInner(
                GTRecipe recipe,
                Object2LongMap<FluidIngredient> left,
                boolean simulate,
                int slot
            ) {
                if (!machine.slotAllowsRecipe(slot, recipe)) {
                    return false;
                }
                return super.meHandleRecipeInner(recipe, left, simulate, slot);
            }

            @Override
            public List<FluidIngredient> meHandleRecipeOutputInner(
                List<FluidIngredient> left, boolean simulate
            ) {
                return machine.collectFluidOutputs(left, simulate);
            }
        }
    }

    private String strongMatchRejectReason(int slot, GTRecipe recipe) {
        ItemStack stack = patternStackForSlot(slot);
        if (stack.isEmpty() || recipe == null || recipe.recipeType == null || recipe.recipeType.registryName == null) {
            return null;
        }
        String patternType = tagString(stack, TAG_SHANHAI_RECIPE_TYPE);
        String patternId = tagString(stack, TAG_SHANHAI_RECIPE_ID);
        if (patternType.isEmpty() || patternId.isEmpty()) {
            return "missing";
        }
        ResourceLocation patternRl = ResourceLocation.tryParse(patternId);
        if (patternRl == null) {
            return "missing";
        }
        if (
            !canonicalTypeId(patternType)
                .equals(canonicalTypeId(recipe.recipeType.registryName.toString()))
        ) {
            return "identity";
        }
        ResourceLocation recipeRl = recipe.getId();
        if (recipeRl != null && patternRl.equals(recipeRl)) {
            return null;
        }
        String prefix = recipe.recipeType.registryName.getPath() + "/";
        if (!patternRl.getPath().startsWith(prefix)) {
            return "prefix";
        }
        Level level = getLevel();
        if (level == null || level.getRecipeManager().byKey(patternRl).isEmpty()) {
            return "unresolved";
        }
        return "identity";
    }

    private void noteCrossRejectForReidentify(int slot) {
        try {
            ensureSlotRecipeTypeArray();
            if (slot < 0 || slot >= slotRecipeType.length) {
                return;
            }
            List<GTRecipeType> types = getAvailableRecipeTypes();
            if (manualTypeIndexOf(slot, types) >= 0) {
                return;
            }
            if (!tagString(patternStackForSlot(slot), TAG_SHANHAI_RECIPE_TYPE).isEmpty()) {
                return;
            }
            if (crossRejectCounts == null || crossRejectCounts.length < slotRecipeType.length) {
                crossRejectCounts = new int[slotRecipeType.length];
            }
            if (++crossRejectCounts[slot] < CROSS_REJECT_REIDENTIFY_THRESHOLD) {
                return;
            }
            long nowTick = getLevel() == null ? 0L : getLevel().getGameTime();
            if (crossRejectCooldownUntil == null || crossRejectCooldownUntil.length < crossRejectCounts.length) {
                long[] grown = new long[crossRejectCounts.length];
                if (crossRejectCooldownUntil != null) {
                    System.arraycopy(
                        crossRejectCooldownUntil, 0, grown, 0, crossRejectCooldownUntil.length
                    );
                }
                crossRejectCooldownUntil = grown;
            }
            if (nowTick < crossRejectCooldownUntil[slot]) {
                return;
            }
            crossRejectCooldownUntil[slot] = nowTick + CROSS_REJECT_COOLDOWN_TICKS;
            crossRejectCounts[slot] = 0;
            clearSlotTypeCache(slot);

        } catch (Throwable ignored) {}
    }

    private ItemStack patternStackForSlot(int slot) {
        ItemStackTransfer inventory = getPatternInventory();
        return inventory != null && slot >= 0 && slot < inventory.getSlots() ? inventory.getStackInSlot(slot) :
            ItemStack.EMPTY;
    }

    boolean slotAllowsRecipe(int slot, GTRecipe recipe) {
        if (recipe == null || slot < 0) {
            return true;
        }
        try {
            List<GTRecipeType> types = getAvailableRecipeTypes();
            int detected = recipeTypeOfSlot(slot);
            // 组装槽的料去跑换算表，跨表是设计内行为 ⇒ 不拦（否则主机停在"有料不加工"）。
            boolean multiTypeHost = hostSearchesAllRecipeTypes();
            boolean crossType = false;
            if (!multiTypeHost) {
                long candidates = slotCandidateMask(slot);
                if (candidates != 0L) {
                    long bit = typeBit(types, recipe.recipeType);
                    if (bit != 0L && (candidates & bit) == 0L) {
                        crossType = true;
                    }
                }
                if (!crossType && detected >= 0 && detected < types.size()) {
                    GTRecipeType expected = types.get(detected);
                    if (
                        expected != null && recipe.recipeType != expected &&
                            !PatternTypeGate.allows(expected, recipe.recipeType)
                    ) {
                        crossType = true;
                    }
                }
            }
            if (crossType) {
                noteCrossRejectForReidentify(slot);
                return false;
            }

            if (GTLModularConfig.isPatternStrongMatchEnabled()) {
                String strongKind = strongMatchRejectReason(slot, recipe);
                if (strongKind != null) {
                    return false;
                }
            }

            if (!GTLModularConfig.isPatternIdentityGateEnabled()) {
                return true;
            }

            if (multiTypeHost) {
                return true;
            }
            if (detected < 0) {
                return true;
            }
            ItemStackTransfer inventory = getPatternInventory();
            if (inventory == null || slot >= inventory.getSlots()) {
                return true;
            }
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                return true;
            }
            Level level = getLevel();
            if (level == null) {
                return true;
            }
            IPatternDetails pattern = getRealPatternHelper()
                .processPatternWithCircuit(
                    stack, count -> {}, level, IDENTITY_KEEP_ALL_OUTPUTS
                );
            if (pattern == null) {
                return true;
            }
            return patternIdentityMatches(recipe, pattern);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static final boolean IDENTITY_KEEP_ALL_OUTPUTS = true;

    public static boolean patternIdentityMatches(GTRecipe recipe, IPatternDetails pattern) {
        if (recipe == null || pattern == null) {
            return true;
        }
        Set<Item> patternOutItems = new HashSet<>();
        Set<Fluid> patternOutFluids = new HashSet<>();
        collectFingerprint(pattern.getOutputs(), patternOutItems, patternOutFluids);

        Set<Item> patternInItems = new HashSet<>();
        Set<Fluid> patternInFluids = new HashSet<>();
        IPatternDetails.IInput[] inputs = pattern.getInputs();
        if (inputs != null) {
            for (IPatternDetails.IInput input : inputs) {
                if (input != null) {
                    collectFingerprint(input.getPossibleInputs(), patternInItems, patternInFluids);
                }
            }
        }

        if (!recipeInputItemsCovered(recipe, patternInItems) || !recipeInputFluidsCovered(recipe, patternInFluids)) {
            return false;
        }

        // 输出：**样板声明的每一个产物都必须是配方产物**（样板产物 ⊆ 配方产物）。
        // （带 gtlcore 声明类型 NBT 的样板会在扣料闸被直接拒绝 ⇒ 表现为「原料正确也不工作」）。
        // 样板里写了的产物，配方必须**都**产得出来（只比物品/流体身份，不比数量、不比 NBT）；
        // 样板允许只写配方的一部分产物 ⇒ 兼容「删掉副产物、只留自己想要的」这种写法。
        return patternOutputsCoveredByRecipe(recipe, patternOutItems, patternOutFluids);
    }

    private static void collectFingerprint(
        GenericStack[] stacks, Set<Item> items, Set<Fluid> fluids
    ) {
        if (stacks == null) {
            return;
        }
        for (GenericStack stack : stacks) {
            if (stack == null) {
                continue;
            }
            AEKey key = stack.what();
            if (key instanceof AEItemKey itemKey) {
                items.add(itemKey.getItem());
            } else if (key instanceof AEFluidKey fluidKey) {
                fluids.add(fluidKey.getFluid());
            }
        }
    }

    private static boolean recipeInputItemsCovered(GTRecipe recipe, Set<Item> patternItems) {
        List<Content> contents = recipe.getInputContents(ItemRecipeCapability.CAP);
        if (contents == null || contents.isEmpty()) {
            return true;
        }
        for (Content content : contents) {
            if (content == null || content.chance <= 0) {
                continue;
            }
            if (!(content.getContent() instanceof Ingredient ingredient)) {
                continue;
            }
            if (isCircuitIngredient(ingredient)) {
                continue;
            }
            if (!ingredientCoveredByItems(ingredient, patternItems)) {
                return false;
            }
        }
        return true;
    }

    private static boolean recipeInputFluidsCovered(GTRecipe recipe, Set<Fluid> patternFluids) {
        List<Content> contents = recipe.getInputContents(FluidRecipeCapability.CAP);
        if (contents == null || contents.isEmpty()) {
            return true;
        }
        for (Content content : contents) {
            if (content == null || content.chance <= 0) {
                continue;
            }
            if (!(content.getContent() instanceof FluidIngredient ingredient)) {
                continue;
            }
            if (!fluidIngredientCoveredByFluids(ingredient, patternFluids)) {
                return false;
            }
        }
        return true;
    }

    private static boolean patternOutputsCoveredByRecipe(
        GTRecipe recipe, Set<Item> patternOutItems, Set<Fluid> patternOutFluids
    ) {
        if (
            (patternOutItems == null || patternOutItems.isEmpty()) &&
                (patternOutFluids == null || patternOutFluids.isEmpty())
        ) {
            return false;
        }
        return allItemOutputsCovered(recipe, patternOutItems) && allFluidOutputsCovered(recipe, patternOutFluids);
    }

    private static boolean allItemOutputsCovered(GTRecipe recipe, Set<Item> patternItems) {
        if (patternItems == null || patternItems.isEmpty()) {
            return true;
        }
        List<Content> contents = recipe.getOutputContents(ItemRecipeCapability.CAP);
        if (contents == null || contents.isEmpty()) {
            return false;
        }
        for (Item item : patternItems) {
            if (item == null) {
                continue;
            }
            if (!itemCoveredByOutputContents(item, contents)) {
                return false;
            }
        }
        return true;
    }

    private static boolean itemCoveredByOutputContents(Item item, List<Content> contents) {
        ItemStack probe = new ItemStack(item);
        for (Content content : contents) {
            if (content == null || !(content.getContent() instanceof Ingredient ingredient)) {
                continue;
            }
            if (ingredientAcceptsItem(ingredient, probe)) {
                return true;
            }
        }
        return false;
    }

    private static boolean ingredientAcceptsItem(Ingredient ingredient, ItemStack probe) {
        try {
            if (ingredient.test(probe)) {
                return true;
            }
        } catch (RuntimeException | Error ignored) {}
        ItemStack[] stacks = ingredient.getItems();
        if (stacks == null || stacks.length == 0) {
            return true;
        }
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty() && stack.getItem() == probe.getItem()) {
                return true;
            }
        }
        return false;
    }

    private static boolean allFluidOutputsCovered(GTRecipe recipe, Set<Fluid> patternFluids) {
        if (patternFluids == null || patternFluids.isEmpty()) {
            return true;
        }
        List<Content> contents = recipe.getOutputContents(FluidRecipeCapability.CAP);
        if (contents == null || contents.isEmpty()) {
            return false;
        }
        for (Fluid fluid : patternFluids) {
            if (fluid == null || fluid == Fluids.EMPTY) {
                continue;
            }
            if (!fluidCoveredByOutputContents(fluid, contents)) {
                return false;
            }
        }
        return true;
    }

    private static boolean fluidCoveredByOutputContents(Fluid fluid, List<Content> contents) {
        for (Content content : contents) {
            if (content == null || !(content.getContent() instanceof FluidIngredient ingredient)) {
                continue;
            }
            FluidStack[] stacks = ingredient.getStacks();
            if (stacks == null || stacks.length == 0) {
                return true;
            }
            for (FluidStack stack : stacks) {
                if (stack != null && !stack.isEmpty() && stack.getFluid() == fluid) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean primaryItemOutputCovered(GTRecipe recipe, Set<Item> patternItems) {
        List<Content> contents = recipe.getOutputContents(ItemRecipeCapability.CAP);
        if (contents == null) {
            return false;
        }
        for (Content content : contents) {
            if (content != null && content.getContent() instanceof Ingredient ingredient) {
                return ingredientCoveredByItems(ingredient, patternItems);
            }
        }
        return false;
    }

    private static boolean primaryFluidOutputCovered(GTRecipe recipe, Set<Fluid> patternFluids) {
        List<Content> contents = recipe.getOutputContents(FluidRecipeCapability.CAP);
        if (contents == null) {
            return false;
        }
        for (Content content : contents) {
            if (content != null && content.getContent() instanceof FluidIngredient ingredient) {
                return fluidIngredientCoveredByFluids(ingredient, patternFluids);
            }
        }
        return false;
    }

    private static boolean ingredientCoveredByItems(Ingredient ingredient, Set<Item> patternItems) {
        ItemStack[] stacks = ingredient.getItems();
        if (stacks == null || stacks.length == 0) {
            return true;
        }
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty() && patternItems.contains(stack.getItem())) {
                return true;
            }
        }
        return false;
    }

    private static boolean fluidIngredientCoveredByFluids(
        FluidIngredient ingredient, Set<Fluid> patternFluids
    ) {
        FluidStack[] stacks = ingredient.getStacks();
        if (stacks == null || stacks.length == 0) {
            return true;
        }
        for (FluidStack stack : stacks) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            Fluid fluid = stack.getFluid();
            if (fluid != null && fluid != Fluids.EMPTY && patternFluids.contains(fluid)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCircuitIngredient(Ingredient ingredient) {
        ItemStack[] stacks = ingredient.getItems();
        if (stacks == null) {
            return false;
        }
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty() && IntCircuitBehaviour.isIntegratedCircuit(stack)) {
                return true;
            }
        }
        return false;
    }

    private boolean rewriteCacheBuilt;

    /** 防重入：通知网络刷新样板时，gtlcore 可能回调 onPatternChange → invalidateRewriteCache。 */
    private boolean refreshingPatterns;

    private boolean foaBridgeWarned;

    private int[] crossRejectCounts;
    private long[] crossRejectCooldownUntil;
    private static final int CROSS_REJECT_REIDENTIFY_THRESHOLD = 10;
    private static final int CROSS_REJECT_COOLDOWN_TICKS = 400;

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        // 为什么必须这样：我们改写样板会让"样板声明量"自身乘 N，与 AE 的 operations 放大重复且在相乘
        // 所以 isFoaRewriteActive() 时仍然要报改写样板，否则「神锻样板模式」形同虚设（玩家实机反馈）。
        // 一行回退：把 PATTERN_REWRITE_DISABLED 改成 false（恢复两侧同倍的旧倍率）。
        if (PATTERN_REWRITE_DISABLED && !isFoaRewriteActive()) {
            return filterCatalystsForAe(super.getAvailablePatterns());
        }
        if (rewriteCacheBuilt && rewrittenPatterns != null) {
            return filterCatalystsForAe(rewrittenPatterns);
        }
        List<IPatternDetails> base = super.getAvailablePatterns();
        if (base.isEmpty() || !isRewriteEnabled()) {
            invalidateRewriteCache();
            return filterCatalystsForAe(base);
        }
        if (!rewriteCacheBuilt) {
            rebuildRewriteCache(base);
            rewriteCacheBuilt = true;
        }
        return filterCatalystsForAe(
            rewrittenPatterns == null || rewrittenPatterns.isEmpty() ? base : rewrittenPatterns
        );
    }

    private boolean isRewriteEnabled() {
        return foaMode || patternScale > 1 || patternDivScale > 1;
    }

    private boolean isFoaRewriteActive() {
        return foaMode && foaMultiplier > 1;
    }

    private int clampedFoaMultiplier() {
        return Math.max(MIN_FOA_MULTIPLIER, Math.min(MAX_FOA_MULTIPLIER, foaMultiplier));
    }

    private int effectiveMul() {
        int bothMul = foaMode ? Math.max(MIN_FOA_MULTIPLIER, Math.min(MAX_FOA_MULTIPLIER, foaMultiplier)) : 1;
        int sideMul = Math.max(MIN_SCALE, Math.min(MAX_SCALE, patternScale));
        return bothMul * sideMul;
    }

    private int effectiveDiv() {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, patternDivScale));
    }

    private String describeEffectiveScale() {
        if (isFoaRewriteActive()) {
            return "神锻输出×" + clampedFoaMultiplier() + "(FOA)";
        }
        return "两侧×" + effectiveMul() + "÷" + effectiveDiv();
    }

    public void invalidateRewriteCache() {
        rewrittenPatterns = null;
        rewrittenToOriginal.clear();
        rewriteCacheBuilt = false;
        // 样板内容变了 ⇒「摘催化剂」的 AE 样板表缓存也必须重建（否则 AE 会拿着旧过滤视图）
        catalystFilteredPatterns = null;
        catalystFilterFingerprint = Long.MIN_VALUE;
        catalystFilterToOriginal.clear();
        notifyPatternsChanged();
    }

    // ⇒ **这条路本来就会通知 AE**。这里只补一句**幂等**的置位（万一将来的 gtlcore 版本改掉那个调用，
    // 我们不会静默失灵；置位是幂等的，多置一次代价为零）。

    @Override
    public boolean pasteFromTag(CompoundTag tag) {
        boolean ok = super.pasteFromTag(tag);
        if (ok) {
            // 批量路径：整批只置**一次**（置位本身廉价且幂等；消费在每 tick 的既有通道里）
            markPatternTableStale("批量粘贴pasteFromTag");
        }
        return ok;
    }

    @Override
    public CompoundTag cutToTag(CompoundTag tag) {
        CompoundTag result = super.cutToTag(tag);
        markPatternTableStale("批量剪切cutToTag");
        return result;
    }

    @Override
    public void copyFromTag(CompoundTag tag, ServerPlayer player) {
        super.copyFromTag(tag, player);
        markPatternTableStale("批量覆盖copyFromTag");
    }

    private void notifyPatternsChanged() {
        refreshPatternsNow();
    }

    /** 真正执行一次「重算样板表 + 通知 AE 重新取样板」（防重入；远端/异常一律放过）。 */
    private void refreshPatternsNow() {
        if (isRemote() || refreshingPatterns) {
            return;
        }
        refreshingPatterns = true;
        try {
            reCalculatePatternSlotMap();
            IManagedGridNode mainNode = getMainNode();
            IGrid grid = mainNode.getGrid();
            if (grid != null) {
                ICraftingService crafting = grid.getCraftingService();
                IGridNode node = mainNode.getNode();
                if (crafting != null && node != null) {
                    crafting.refreshNodeCraftingProvider(node);
                }
            }
            ICraftingProvider.requestUpdate(mainNode);
        } catch (RuntimeException ignored) {} finally {
            refreshingPatterns = false;
        }
    }

    private void rebuildRewriteCache(List<IPatternDetails> base) {
        rewrittenToOriginal.clear();
        List<IPatternDetails> result = new ArrayList<>(base.size());
        int changedCount = 0;
        for (IPatternDetails details : base) {
            IPatternDetails rewritten = rewritePattern(details);
            if (rewritten == null || rewritten == details) {
                result.add(details);
                continue;
            }
            result.add(rewritten);
            rewrittenToOriginal.put(rewritten, details);
            changedCount++;
        }
        rewrittenPatterns = changedCount > 0 ? result : null;
    }

    private IPatternDetails rewritePattern(IPatternDetails details) {
        Level level = getLevel();
        if (level == null || !(details instanceof AEProcessingPattern pattern)) {
            return null;
        }
        if (isFoaRewriteActive()) {
            IPatternDetails rewritten = rewriteFoaPattern(details, level, clampedFoaMultiplier());
            return rewritten == null || rewritten == details ? null : rewritten;
        }
        int bothMul = foaMode ? Math.max(MIN_FOA_MULTIPLIER, Math.min(MAX_FOA_MULTIPLIER, foaMultiplier)) : 1;
        int sideMul = Math.max(MIN_SCALE, Math.min(MAX_SCALE, patternScale));
        int sideDiv = Math.max(MIN_SCALE, Math.min(MAX_SCALE, patternDivScale));
        int mul = bothMul * sideMul;
        int div = sideDiv;
        if (mul == 1 && div == 1) {
            return null;
        }
        try {
            GenericStack[] inputs = scaleStacks(pattern.getSparseInputs(), mul, div);
            GenericStack[] outputs = scaleStacks(pattern.getSparseOutputs(), mul, div);
            ItemStack encoded = PatternDetailsHelper.encodeProcessingPattern(inputs, outputs);
            if (encoded == null || encoded.isEmpty()) {
                return null;
            }
            return PatternDetailsHelper.decodePattern(encoded, level);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private IPatternDetails rewriteFoaPattern(
        IPatternDetails details, Level level, int multiplier
    ) {
        try {
            IPatternDetails rewritten = FoaBridge.rewrite(details, level, multiplier);
            if (rewritten != null) {
                return rewritten;
            }
        } catch (Throwable failure) {
            if (!foaBridgeWarned) {
                foaBridgeWarned = true;
                GTLModular.LOGGER.warn(
                    "[gtlmodular] 神锻模式: 调用 gtladditions 的 FOA 改写失败，" + "改用内置「仅输出×N」兜底（{}）",
                    failure.toString()
                );
            }
        }
        return rewriteFoaOutputsOnly(details, level, multiplier);
    }

    private static final class FoaBridge {

        private FoaBridge() {}

        static IPatternDetails rewrite(IPatternDetails details, Level level, int multiplier) {
            return MEBufferPatternHelperExtensions.rewriteForgeOfTheAntichristPattern(
                details, level, multiplier
            );
        }
    }

    private static IPatternDetails rewriteFoaOutputsOnly(
        IPatternDetails details, Level level, int multiplier
    ) {
        if (!(details instanceof AEProcessingPattern pattern)) {
            return details;
        }
        try {
            GenericStack[] inputs = pattern.getSparseInputs();
            GenericStack[] outputs = pattern.getSparseOutputs();
            if (outputs == null) {
                return details;
            }
            List<GenericStack> scaled = new ArrayList<>(outputs.length);
            for (GenericStack output : outputs) {
                if (output == null) {
                    continue;
                }
                long amount = output.amount() > Long.MAX_VALUE / Math.max(1, multiplier) ? Long.MAX_VALUE :
                    output.amount() * (long) multiplier;
                scaled.add(new GenericStack(output.what(), amount));
            }
            ItemStack encoded = PatternDetailsHelper.encodeProcessingPattern(
                inputs, scaled.toArray(new GenericStack[0])
            );
            if (encoded == null || encoded.isEmpty()) {
                return details;
            }
            IPatternDetails decoded = PatternDetailsHelper.decodePattern(encoded, level);
            return decoded == null ? details : decoded;
        } catch (Throwable ignored) {
            return details;
        }
    }

    /** 把一组 stack 的量 ×mul÷div（向下取整但至少留 1，避免出现 0 数量的 stack）。 */
    private static GenericStack[] scaleStacks(GenericStack[] source, int mul, int div) {
        if (source == null) {
            return null;
        }
        GenericStack[] result = new GenericStack[source.length];
        for (int i = 0; i < source.length; i++) {
            GenericStack stack = source[i];
            if (stack == null) {
                continue;
            }
            long amount = stack.amount() * (long) mul / Math.max(1, div);
            result[i] = new GenericStack(stack.what(), Math.max(1, amount));
        }
        return result;
    }

    public int getPatternScale() {
        return patternScale;
    }

    public void setPatternScale(int scale) {
        int next = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));

        this.patternScale = next;
        invalidateRewriteCache();
    }

    public int getPatternDivScale() {
        return patternDivScale;
    }

    public void setPatternDivScale(int scale) {
        int next = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));

        this.patternDivScale = next;
        invalidateRewriteCache();
    }

    public boolean isOutputMode() {
        return isOutputMode;
    }

    @Deprecated
    public void toggleOutputMode() {
        this.isOutputMode = !isOutputMode;
        invalidateRewriteCache();
    }

    public boolean isFoaModeEnabled() {
        return foaMode;
    }

    public void setFoaModeEnabled(boolean enabled) {
        this.foaMode = enabled;
        invalidateRewriteCache();
    }

    public int getFoaPatternOutputMultiplier() {
        return foaMultiplier;
    }

    public void setFoaPatternOutputMultiplier(int multiplier) {
        this.foaMultiplier = Math.max(MIN_FOA_MULTIPLIER, Math.min(MAX_FOA_MULTIPLIER, multiplier));
        invalidateRewriteCache();
    }

    public int getCatalystViewSlot() {
        return catalystViewSlot;
    }

    public void setCatalystViewSlot(int slot) {
        this.catalystViewSlot = Math.max(1, Math.min(getCatalystSlotCount(), slot));
    }

    public boolean isCatalystPageOpen() {
        return catalystPageOpen;
    }

    public void setCatalystPageOpen(boolean open) {
        this.catalystPageOpen = open;
    }

    public int getCatalystSlotCount() {
        return Math.max(1, slotCount());
    }

    // 要连槽对象一起惰性必须换父类，而换父类会失去 Enhancedcore 的 IV 样板仓兼容（见评估报告 §四-1）✗。
    // `markPatternTableStale`），那套的 NBT 格式写在 `tag`/`cut` 键里、**不带逐槽元数据**
    // 读侧**只读兼容** gtlcore 的两个键（见 LazyPatternArchiveCodec 的 LEGACY_*）。

    public int archiveCapacity() {
        ItemStackTransfer inventory = getPatternInventory();
        return inventory == null ? 0 : inventory.getSlots();
    }

    public int archiveMaxCapacity() {
        return maxPatternCount;
    }

    public int archiveReserve() {
        return 0;
    }

    public boolean archiveCanFit(int needed) {
        return needed <= maxPatternCount;
    }

    public int archiveHighestUsedSlot() {
        ItemStackTransfer inventory = getPatternInventory();
        if (inventory == null) {
            return -1;
        }
        for (int i = inventory.getSlots() - 1; i >= 0; i--) {
            try {
                ItemStack stack = inventory.getStackInSlot(i);
                if (stack != null && !stack.isEmpty()) {
                    return i;
                }
            } catch (Throwable ignored) {
                // 单槽读不出来 ⇒ 跳过它（绝不因此丢掉别的槽）
            }
        }
        return -1;
    }

    public ItemStack archivePatternAt(int slot) {
        ItemStackTransfer inventory = getPatternInventory();
        return inventory == null ? ItemStack.EMPTY : inventory.getStackInSlot(slot);
    }

    public boolean isArchiveIncludeSettings() {
        return archiveIncludeSettings;
    }

    public void setArchiveIncludeSettings(boolean value) {
        this.archiveIncludeSettings = value;
    }

    public boolean isArchiveIncludeName() {
        return archiveIncludeName;
    }

    public void setArchiveIncludeName(boolean value) {
        this.archiveIncludeName = value;
    }

    public boolean isArchiveAlignSlots() {
        return archiveAlignSlots;
    }

    public void setArchiveAlignSlots(boolean value) {
        this.archiveAlignSlots = value;
    }

    public LazyPatternArchiveCodec.PlaceMode archivePlaceMode() {
        return archiveAlignSlots ? LazyPatternArchiveCodec.PlaceMode.ALIGN : LazyPatternArchiveCodec.PlaceMode.APPEND;
    }

    public int[] archiveSummary() {
        int count = 0;
        int min = -1;
        int max = -1;
        ItemStackTransfer inventory = getPatternInventory();
        int capacity = archiveCapacity();
        for (int i = 0; i < capacity; i++) {
            ItemStack stack;
            try {
                stack = inventory == null ? ItemStack.EMPTY : inventory.getStackInSlot(i);
            } catch (Throwable ignored) {
                continue;
            }
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            count++;
            if (min < 0) {
                min = i;
            }
            max = i;
        }
        return new int[] { count, min + 1, max + 1 };
    }

    private static final String ARCHIVE_KEY_PATTERN_SCALE = "gtlmodular$lazy_pattern_scale";
    private static final String ARCHIVE_KEY_PATTERN_DIV_SCALE = "gtlmodular$lazy_pattern_div_scale";
    private static final String ARCHIVE_KEY_FOA_MODE = "gtlmodular$lazy_foa_mode";
    private static final String ARCHIVE_KEY_FOA_MULTIPLIER = "gtlmodular$lazy_foa_multiplier";
    private static final String ARCHIVE_KEY_OUTPUT_MODE = "gtlmodular$lazy_output_mode";
    private static final String MOLTEN_KEY_PATTERN_SCALE = "gtlmodular$pattern_scale";
    private static final String MOLTEN_KEY_PATTERN_DIV_SCALE = "gtlmodular$pattern_div_scale";
    private static final String MOLTEN_KEY_FOA_MODE = "gtlmodular$foa_mode";
    private static final String MOLTEN_KEY_FOA_MULTIPLIER = "gtlmodular$foa_multiplier";
    private static final String MOLTEN_KEY_OUTPUT_MODE = "gtlmodular$output_mode";
    private static final String ARCHIVE_KEY_CATALYST_ITEMS = "items";
    private static final String ARCHIVE_KEY_CATALYST_FLUIDS = "fluids";
    private static final String ARCHIVE_KEY_CATALYST_COUNT = "count";
    private static final int DEFAULT_CACHE_RECIPE_COUNT = 1;

    public LazyPatternArchiveCodec.Payload buildArchivePayload(
        boolean includeSettings, boolean includeName
    ) {
        LazyPatternArchiveCodec.Payload payload = new LazyPatternArchiveCodec.Payload();
        payload.capacity = archiveCapacity();
        payload.includeSettings = includeSettings;
        payload.includeName = includeName;
        payload.name = getCustomName() == null ? "" : getCustomName();
        payload.dimension = archiveDimensionId();
        payload.pos = getPos() == null ? 0L : getPos().asLong();
        if (includeSettings) {
            CompoundTag settings = new CompoundTag();
            settings.putInt(ARCHIVE_KEY_PATTERN_SCALE, patternScale);
            settings.putInt(ARCHIVE_KEY_PATTERN_DIV_SCALE, patternDivScale);
            settings.putBoolean(ARCHIVE_KEY_FOA_MODE, foaMode);
            settings.putInt(ARCHIVE_KEY_FOA_MULTIPLIER, foaMultiplier);
            settings.putBoolean(ARCHIVE_KEY_OUTPUT_MODE, isOutputMode);
            payload.settings = settings;
        }
        ensureSlotRecipeTypeArray();
        ItemStackTransfer inventory = getPatternInventory();
        int capacity = archiveCapacity();
        int highest = -1;
        for (int i = 0; i < capacity; i++) {
            ItemStack stack;
            try {
                stack = inventory == null ? ItemStack.EMPTY : inventory.getStackInSlot(i);
            } catch (Throwable ignored) {
                continue; // 这一槽读不出来 ⇒ 跳过它（绝不因此丢掉别的槽）
            }
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            Integer recipeType = null;
            if (slotRecipeType != null && i < slotRecipeType.length && slotRecipeType[i] != TYPE_NOT_TRIED) {
                recipeType = slotRecipeType[i];
            }
            ResourceLocation manual = manualSlotTypes.get(i);
            CompoundTag catalyst = buildArchivedCatalyst(i);
            payload.entries.add(
                new LazyPatternArchiveCodec.Entry(
                    i, stack.copy(), recipeType, manual, catalyst
                )
            );
            if (i > highest) {
                highest = i;
            }
        }
        payload.slotCount = highest + 1;
        payload.patternCount = payload.entries.size();
        return payload;
    }

    private CompoundTag buildArchivedCatalyst(int slot) {
        try {
            CompoundTag entry = new CompoundTag();
            if (slot >= 0 && slot < catalystItems.length && hasAnyCatalystItem(catalystItems[slot])) {
                entry.put(ARCHIVE_KEY_CATALYST_ITEMS, catalystItems[slot].serializeNBT());
            }
            if (slot >= 0 && slot < catalystFluids.length && hasAnyCatalystFluid(catalystFluids[slot])) {
                entry.put(ARCHIVE_KEY_CATALYST_FLUIDS, catalystFluids[slot].serializeNBT());
            }
            if (slot >= 0 && slot < cacheRecipeCount.length) {
                // 阈值语义与原惰性总成 cacheRecipeCountAt(slot) 同口径（夹到 >=1，避免 byte 里的 0/负数被当成阈值）
                int count = Math.max(1, (int) cacheRecipeCount[slot]);
                if (count != DEFAULT_CACHE_RECIPE_COUNT) {
                    entry.putByte(ARCHIVE_KEY_CATALYST_COUNT, (byte) count);
                }
            }
            return entry.isEmpty() ? null : entry;
        } catch (Throwable failure) {

            return null;
        }
    }

    private static boolean hasAnyCatalystItem(ItemStackTransfer transfer) {
        if (transfer == null) {
            return false;
        }
        for (int i = 0; i < transfer.getSlots(); i++) {
            if (!transfer.getStackInSlot(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAnyCatalystFluid(FluidTransferList fluids) {
        if (fluids == null) {
            return false;
        }
        for (int i = 0; i < fluids.getTanks(); i++) {
            if (!fluids.getFluidInTank(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private String archiveDimensionId() {
        try {
            Level level = getLevel();
            return level == null ? "" : level.dimension().location().toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    void archiveWritePattern(int slot, ItemStack stack) {
        ItemStackTransfer inventory = getPatternInventory();
        if (inventory == null) {
            return;
        }
        // 语义等同原惰性总成 growCapacityForBatchInsert（避免逐槽 +16 的抖动）。
        if (slot >= 0 && slot < maxPatternCount && slot >= patternCapacity()) {
            growCapacityForBatchInsert(slot + 1);
        }
        // 它自己的 pasteFromTag / cutToTag 是**两张都写**的（字节码实证见类顶部 archiveBulkPatternWrite 的注释：
        try {
            InternalInventory terminal = getTerminalPatternInventory();
            if (terminal != null) {
                terminal.setItemDirect(slot, stack);
            }
        } catch (Throwable failure) {

        }
        inventory.setStackInSlot(slot, stack);
        archiveLandedSlots.add(slot);
    }

    void writeArchivedRecipeType(int slot, int recipeType) {
        try {
            ensureSlotRecipeTypeArray();
            if (slotRecipeType != null && slot >= 0 && slot < slotRecipeType.length) {
                slotRecipeType[slot] = recipeType;
            }
            if (slot >= 0 && slot < slotTypeCandidates.length) {
                slotTypeCandidates[slot] = recipeType >= 0 && recipeType < Long.SIZE - 1 ? (1L << recipeType) : 0L;
                slotTypeRetryAt[slot] = 0L;
            }
        } catch (Throwable ignored) {}
    }

    void writeArchivedManualType(int slot, ResourceLocation typeId) {
        try {
            if (slot < 0 || slot >= maxPatternCount || typeId == null) {
                return;
            }
            manualSlotTypes.put(slot, typeId);
            refreshManualAssignDisplay();
        } catch (Throwable ignored) {}
    }

    boolean writeArchivedCatalyst(int slot, CompoundTag catalyst) {
        if (catalyst == null || catalyst.isEmpty() || slot < 0 || slot >= maxPatternCount) {
            return false;
        }
        boolean wrote = false;
        try {
            if (
                catalyst.contains(ARCHIVE_KEY_CATALYST_ITEMS, Tag.TAG_COMPOUND) && slot < catalystItems.length &&
                    catalystItems[slot] != null
            ) {
                ItemStackTransfer items = catalystItems[slot];
                items.deserializeNBT(catalyst.getCompound(ARCHIVE_KEY_CATALYST_ITEMS));
                try {
                    items.onContentsChanged();
                } catch (Throwable ignored) {}
                wrote = true;
            }
            if (
                catalyst.contains(ARCHIVE_KEY_CATALYST_FLUIDS, Tag.TAG_COMPOUND) && slot < catalystFluids.length &&
                    catalystFluids[slot] != null
            ) {
                FluidTransferList fluids = catalystFluids[slot];
                fluids.deserializeNBT(catalyst.getCompound(ARCHIVE_KEY_CATALYST_FLUIDS));
                try {
                    fluids.onContentsChanged();
                } catch (Throwable ignored) {}
                wrote = true;
            }
            if (catalyst.contains(ARCHIVE_KEY_CATALYST_COUNT, Tag.TAG_BYTE) && slot < cacheRecipeCount.length) {
                byte count = (byte) Math.max(1, (int) catalyst.getByte(ARCHIVE_KEY_CATALYST_COUNT));
                if (cacheRecipeCount[slot] != count) {
                    cacheRecipeCount[slot] = count;
                    if (hasRecipeCacheInSlot(slot)) {
                        removeSlotFromGTRecipeCache(slot);
                    }
                }
                wrote = true;
            }
        } catch (Throwable failure) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 猪咪样板总成归档：第 {} 槽催化剂写入失败（该槽催化剂保持原样）pos={} 原因={}",
                slot + 1,
                getPos(),
                failure.toString()
            );
        }
        return wrote;
    }

    void writeArchivedSettings(CompoundTag settings) {
        if (settings == null || settings.isEmpty()) {
            return;
        }
        try {
            Integer scale = archiveSettingInt(
                settings, ARCHIVE_KEY_PATTERN_SCALE, MOLTEN_KEY_PATTERN_SCALE
            );
            if (scale != null) {
                patternScale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
            }
            Integer div = archiveSettingInt(
                settings, ARCHIVE_KEY_PATTERN_DIV_SCALE, MOLTEN_KEY_PATTERN_DIV_SCALE
            );
            if (div != null) {
                patternDivScale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, div));
            }
            Integer foaMulti = archiveSettingInt(
                settings, ARCHIVE_KEY_FOA_MULTIPLIER, MOLTEN_KEY_FOA_MULTIPLIER
            );
            if (foaMulti != null) {
                foaMultiplier = Math.max(MIN_FOA_MULTIPLIER, Math.min(MAX_FOA_MULTIPLIER, foaMulti));
            }
            Boolean foa = archiveSettingBoolean(settings, ARCHIVE_KEY_FOA_MODE, MOLTEN_KEY_FOA_MODE);
            if (foa != null) {
                foaMode = foa;
            }
            Boolean output = archiveSettingBoolean(
                settings, ARCHIVE_KEY_OUTPUT_MODE, MOLTEN_KEY_OUTPUT_MODE
            );
            if (output != null) {
                isOutputMode = output;
            }
            rewrittenPatterns = null;
            rewrittenToOriginal.clear();
            rewriteCacheBuilt = false;
        } catch (Throwable failure) {

        }
    }

    private static Integer archiveSettingInt(
        CompoundTag settings, String primary, String fallback
    ) {
        if (settings.contains(primary, Tag.TAG_INT)) {
            return settings.getInt(primary);
        }
        if (settings.contains(fallback, Tag.TAG_INT)) {
            return settings.getInt(fallback);
        }
        return null;
    }

    /** 同上，布尔（NBT 里是 byte）。 */
    private static Boolean archiveSettingBoolean(
        CompoundTag settings, String primary, String fallback
    ) {
        if (settings.contains(primary, Tag.TAG_BYTE)) {
            return settings.getBoolean(primary);
        }
        if (settings.contains(fallback, Tag.TAG_BYTE)) {
            return settings.getBoolean(fallback);
        }
        return null;
    }

    void writeArchivedName(String name) {
        try {
            if (name == null || name.isEmpty()) {
                return;
            }
            BufferAutoNaming.adoptPlayerName(this, naming, name);
        } catch (Throwable ignored) {}
    }

    void clearArchiveContent() {
        ItemStackTransfer inventory = getPatternInventory();
        int capacity = archiveCapacity();
        beginArchiveBulkWrite();
        try {
            for (int i = 0; i < capacity; i++) {
                try {
                    if (inventory != null) {
                        inventory.setStackInSlot(i, ItemStack.EMPTY);
                    }
                } catch (Throwable ignored) {}
                try {
                    InternalInventory terminal = getTerminalPatternInventory();
                    if (terminal != null && i < terminal.size()) {
                        terminal.setItemDirect(i, ItemStack.EMPTY);
                    }
                } catch (Throwable ignored) {}
                try {
                    clearSlotTypeCache(i);
                } catch (Throwable ignored) {}
            }
        } catch (Throwable failure) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 猪咪样板总成归档：清空样板失败（已尽力而为）pos={} 原因={}",
                getPos(),
                failure.toString()
            );
        }
        try {
            manualSlotTypes.clear();
            refreshManualAssignDisplay();
        } catch (Throwable ignored) {}
        try {
            for (int i = 0; i < capacity; i++) {
                ItemStackTransfer items = i < catalystItems.length ? catalystItems[i] : null;
                if (items != null) {
                    for (int s = 0; s < items.getSlots(); s++) {
                        items.setStackInSlot(s, ItemStack.EMPTY);
                    }
                    // （private，子类调不到）⇒ 清完必须补一次，催化剂表才会跟着空。
                    try {
                        items.onContentsChanged();
                    } catch (Throwable ignored) {}
                }
                FluidTransferList fluids = i < catalystFluids.length ? catalystFluids[i] : null;
                if (fluids != null) {
                    for (int t = 0; t < fluids.getTanks(); t++) {
                        fluids.setFluidInTank(t, FluidStack.empty());
                    }
                    try {
                        fluids.onContentsChanged();
                    } catch (Throwable ignored) {}
                }
                if (i < cacheRecipeCount.length) {
                    cacheRecipeCount[i] = (byte) DEFAULT_CACHE_RECIPE_COUNT;
                }
            }
        } catch (Throwable failure) {

        }
        try {
            archiveLandedSlots.clear();
        } catch (Throwable ignored) {}
    }

    public void afterArchiveBulkChange() {
        archiveBulkPatternWrite = false;
        if (isRemote()) {
            return;
        }
        try {
            refreshAllByProduct();
        } catch (Throwable failure) {

        }
        try {
            rewrittenPatterns = null;
            rewrittenToOriginal.clear();
            rewriteCacheBuilt = false;
            invalidateCatalystCaches();
            // ②c 作废之后**必须把非空样板槽重新排进热队列**，否则归档/搬运后要等第一次 AE 推料
            try {
                ItemStackTransfer inv = getPatternInventory();
                if (inv != null) {
                    for (int i = 0; i < inv.getSlots(); i++) {
                        if (!inv.getStackInSlot(i).isEmpty()) {
                            queueCatalystWarm(i);
                        }
                    }
                }
            } catch (Throwable ignored) {}
            markPatternTableStale("归档批量收尾(片C)");
        } catch (Throwable failure) {

        }
        try {
            int ldlNonEmpty = 0;
            ItemStackTransfer inv = getPatternInventory();
            if (inv != null) {
                for (int i = 0; i < inv.getSlots(); i++) {
                    ItemStack stack = inv.getStackInSlot(i);
                    if (stack != null && !stack.isEmpty()) {
                        ldlNonEmpty++;
                    }
                }
            }
            int aeNonEmpty = 0;
            InternalInventory term = getTerminalPatternInventory();
            if (term != null) {
                for (int i = 0; i < term.size(); i++) {
                    ItemStack stack = term.getStackInSlot(i);
                    if (stack != null && !stack.isEmpty()) {
                        aeNonEmpty++;
                    }
                }
            }

        } catch (Throwable ignored) {}
        try {
            scheduleRenderUpdate();
        } catch (Throwable ignored) {}
    }

    public static final boolean HAS_PATTERN_SLOT_ARCHIVE_FALLBACK = true;

    @Override
    protected boolean hasPatternInSlot(int slot) {
        if (!HAS_PATTERN_SLOT_ARCHIVE_FALLBACK) {
            return super.hasPatternInSlot(slot);
        }
        try {
            ItemStackTransfer inventory = getPatternInventory();
            if (inventory != null && slot >= 0 && slot < inventory.getSlots()) {
                ItemStack stack = inventory.getStackInSlot(slot);
                if (stack == null || stack.isEmpty()) {
                    return false;
                }
            }
            return super.hasPatternInSlot(slot) || archiveLandedSlots.contains(slot);
        } catch (Throwable ignored) {
            try {
                return super.hasPatternInSlot(slot);
            } catch (Throwable ignoredAgain) {
                return false;
            }
        }
    }

    public static boolean LOOKUP_SIDE_SLOT_NARROWING = true;

    private int lookupNarrowingModeIndex = -1;

    private int isolationOwnModeIndexReadOnly() {
        try {
            List<GTRecipeType> types = getAvailableRecipeTypes();
            int size = types == null ? 0 : types.size();
            if (size <= 0) {
                return -1;
            }
            if (modeCursorIndex >= 0 && modeCursorIndex < size) {
                return modeCursorIndex;
            }
            if (activeRecipeTypeIndex >= 0 && activeRecipeTypeIndex < size) {
                return activeRecipeTypeIndex;
            }
            return -1;
        } catch (Throwable failure) {
            return -1;
        }
    }

    private int lookupNarrowingModeIndex() {
        lookupNarrowingModeIndex = -1;
        if (!LOOKUP_SIDE_SLOT_NARROWING) {
            return -1;
        }
        try {
            int own = isolationOwnModeIndexReadOnly();
            if (own < 0) {
                return -1;
            }
            List<GTRecipeType> types = getAvailableRecipeTypes();
            IRecipeLogicMachine controller = firstRecipeLogicController();
            if (controller == null || types == null || types.isEmpty()) {
                return -1;
            }
            int live = controller.getActiveRecipeType();
            if (live < 0 || live >= types.size()) {
                return -1; // 控制器模式不可解析 ⇒ 不收窄
            }
            if (live != own) {
                return -1;
            }
            if (controller instanceof MultiTypeLookupHost multiTypeHost && multiTypeHost.searchesAllRecipeTypes()) {
                // 而冷槽只能走 MEPatternRecipeHandlePart.handleRecipe 的「遍历 getActiveSlots()」回退分支
                return -1;
            }
            lookupNarrowingModeIndex = own;
            return own;
        } catch (Throwable failure) {
            lookupNarrowingModeIndex = -1;
            return -1;
        }
    }

    private int[] narrowSlotsToCurrentMode(int[] base) {
        if (base == null || base.length == 0) {
            return base;
        }
        if (lookupNarrowingModeIndex() < 0) {
            return base;
        }
        final int mode = lookupNarrowingModeIndex;
        int kept = 0;
        try {
            for (int i = 0; i < base.length; i++) {
                if (slotParticipatesInLookup(base[i])) {
                    base[kept++] = base[i];
                }
            }
        } catch (Throwable failure) {
            return base;
        }
        if (kept == base.length) {
            return base;
        }
        return Arrays.copyOf(base, kept);
    }

    private boolean slotParticipatesInLookup(int slot) {
        try {
            List<GTRecipeType> types = getAvailableRecipeTypes();
            if (types == null || types.isEmpty()) {
                return true;
            }
            int manual = manualTypeIndexOf(slot, types);
            if (manual >= 0) {
                return manual == lookupNarrowingModeIndex;
            }
            final int[] cache = slotRecipeType;
            if (cache == null || slot < 0 || slot >= cache.length) {
                return true;
            }
            int cached = cache[slot];
            if (cached == TYPE_UNKNOWN) {
                return true;
            }
            if (cached == TYPE_NOT_TRIED) {
                return true;
            }
            if (cached < 0 || cached >= types.size()) {
                return true;
            }
            return cached == lookupNarrowingModeIndex;
        } catch (Throwable failure) {
            return true;
        }
    }

    @Override
    protected int[] getActiveSlots() {
        return narrowSlotsToCurrentMode(super.getActiveSlots());
    }

    @Override
    protected int[] getActiveAndUnCachedSlots() {
        return narrowSlotsToCurrentMode(super.getActiveAndUnCachedSlots());
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        try {
            tag.put(TAG_PENDING_OUTPUTS, WideAmounts.write(pending()));
            tag.putInt(TAG_OUTPUT_TRANSFER_LIMIT, getOutputTransferLimit());
        } catch (Throwable ignored) {}
        tag.putInt("gtlmodular$slot_recipe_type_version", SLOT_TYPE_CACHE_VERSION);
        if (slotRecipeType != null) {
            // 超级总成 2048 槽时能从 8KB 降到 0；读侧仍兼容旧的整份数组格式。
            int count = 0;
            for (int v : slotRecipeType) {
                if (v != TYPE_NOT_TRIED) {
                    count++;
                }
            }
            if (count > 0) {
                int[] sparse = new int[count * 2];
                int k = 0;
                for (int i = 0; i < slotRecipeType.length; i++) {
                    if (slotRecipeType[i] != TYPE_NOT_TRIED) {
                        sparse[k++] = i;
                        sparse[k++] = slotRecipeType[i];
                    }
                }
                tag.putIntArray("gtlmodular$slot_recipe_type_sparse", sparse);
            }
        }
        if (!manualSlotTypes.isEmpty()) {
            CompoundTag manual = new CompoundTag();
            manualSlotTypes.forEach((slot, id) -> manual.putString("s" + slot, id.toString()));
            tag.put("gtlmodular$manual_slot_types", manual);
        }
        // 【为什么必须补】这五个字段只带 LDLib 的 @DescSynced、**不带 @Persisted**，而
        tag.putInt("gtlmodular$pattern_scale", patternScale);
        tag.putInt("gtlmodular$pattern_div_scale", patternDivScale);
        tag.putBoolean("gtlmodular$foa_mode", foaMode);
        tag.putInt("gtlmodular$foa_multiplier", foaMultiplier);
        tag.putBoolean("gtlmodular$output_mode", this.isOutputMode);
        if (boundModeType != null) {
            tag.putString("gtlmodular$bound_mode_type", boundModeType.toString());
        }
        // 【向后兼容】键缺失 ⇒ 名字表为空 + 未锁定 = 改动前行为（该模式还没有名字 ⇒ 用显示名写一次）✓；
        if (!this.naming.modeNames.isEmpty()) {
            CompoundTag names = new CompoundTag();
            int written = 0;
            for (Map.Entry<String, String> entry : this.naming.modeNames.entrySet()) {
                if (written >= MAX_SAVED_MODE_NAMES) {
                    break;
                }
                String value = entry.getValue();
                if (entry.getKey() == null || entry.getKey().isEmpty() || value == null || value.isEmpty()) {
                    continue;
                }
                names.putString(
                    entry.getKey(),
                    value.length() > MAX_SAVED_NAME_LENGTH ? value.substring(0, MAX_SAVED_NAME_LENGTH) : value
                );
                written++;
            }
            if (written > 0) {
                tag.put("gtlmodular$mode_names", names);
            }
        }
        if (!this.naming.lockedName.isEmpty()) {
            tag.putString(
                "gtlmodular$locked_name",
                this.naming.lockedName.length() > MAX_SAVED_NAME_LENGTH ?
                    this.naming.lockedName.substring(0, MAX_SAVED_NAME_LENGTH) : this.naming.lockedName
            );
        }
        if (this.naming.playerLocked && !this.naming.lockedName.isEmpty()) {
            tag.putBoolean("gtlmodular$locked_by_player", true);
        }
        if (this.naming.lastAutomaticName != null && !this.naming.lastAutomaticName.isEmpty()) {
            tag.putString(
                NBT_AUTO_NAME,
                this.naming.lastAutomaticName.length() > MAX_SAVED_NAME_LENGTH ?
                    this.naming.lastAutomaticName.substring(0, MAX_SAVED_NAME_LENGTH) : this.naming.lastAutomaticName
            );
        }
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        try {
            pending().clear();
            if (tag.contains(TAG_PENDING_OUTPUTS, Tag.TAG_LIST)) {
                pending()
                    .putAll(
                        WideAmounts.read(
                            tag.getList(TAG_PENDING_OUTPUTS, Tag.TAG_COMPOUND)
                        )
                    );
            }
            if (tag.contains(TAG_OUTPUT_TRANSFER_LIMIT)) {
                this.outputTransferLimit = Math.max(
                    MIN_OUTPUT_TRANSFER_LIMIT,
                    Math.min(
                        MAX_OUTPUT_TRANSFER_LIMIT,
                        tag.getInt(TAG_OUTPUT_TRANSFER_LIMIT)
                    )
                );
            }
        } catch (Throwable ignored) {}
        backfillCapacityAfterLoad();
        int[] sparse = tag.getIntArray("gtlmodular$slot_recipe_type_sparse");
        if (sparse.length > 0) {
            int slots = slotCount();
            if (slots > 0) {
                int[] fresh = new int[slots];
                Arrays.fill(fresh, TYPE_NOT_TRIED);
                for (int i = 0; i + 1 < sparse.length; i += 2) {
                    int slot = sparse[i];
                    if (slot >= 0 && slot < slots) {
                        fresh[slot] = sparse[i + 1];
                    }
                }
                slotRecipeType = fresh;
            }
        } else {
            int[] saved = tag.getIntArray("gtlmodular$slot_recipe_type");
            if (saved.length == slotCount()) {
                slotRecipeType = saved;
            }
        }
        int slotTypeCacheVersion = tag.contains("gtlmodular$slot_recipe_type_version") ?
            tag.getInt("gtlmodular$slot_recipe_type_version") : 1;
        if (slotTypeCacheVersion < SLOT_TYPE_CACHE_VERSION) {
            if (slotRecipeType != null) {
                Arrays.fill(slotRecipeType, TYPE_NOT_TRIED);
            }
            if (slotTypeCandidates != null) {
                Arrays.fill(slotTypeCandidates, 0L);
            }
            if (slotTypeRetryAt != null) {
                Arrays.fill(slotTypeRetryAt, 0L);
            }
        }
        manualSlotTypes.clear();
        CompoundTag manual = tag.getCompound("gtlmodular$manual_slot_types");
        for (String key : manual.getAllKeys()) {
            if (!key.startsWith("s")) {
                continue;
            }
            try {
                int slot = Integer.parseInt(key.substring(1));
                ResourceLocation id = ResourceLocation.tryParse(manual.getString(key));
                if (id != null) {
                    manualSlotTypes.put(slot, id);
                }
            } catch (RuntimeException ignored) {}
        }
        try {
            // 【服务端持久化】客户端那份 BE 的 NBT（区块包/同步）里同样会有这个键，但那不是权威状态
            if (!isRemote() && tag.contains("gtlmodular$bound_mode_type", Tag.TAG_STRING)) {
                ResourceLocation bound = ResourceLocation.tryParse(tag.getString("gtlmodular$bound_mode_type"));
                if (bound != null) {
                    this.boundModeType = bound;
                    this.boundModePendingResolve = true;
                    applyBoundModeTypeIfPossible();
                }
            }
        } catch (Throwable failure) {
            this.boundModeType = null;
            this.boundModePendingResolve = false;
            GTLModular.LOGGER.warn(
                "[gtlmodular] 猪咪样板总成：绑定模式读档失败（已忽略，按未绑定处理）pos={} 原因={}",
                getPos(),
                failure.toString()
            );
        }
        // ③ 读完必须把"上次观察到的名字"清空：否则读档恢复出来的名字会被当成"玩家改名"而误锁 ✗。
        try {
            if (!isRemote()) {
                this.naming.modeNames.clear();
                this.naming.lockedName = "";
                this.naming.observedName = null;
                this.naming.appliedModeKey = null;
                this.naming.lastController = null;
                if (tag.contains("gtlmodular$mode_names", Tag.TAG_COMPOUND)) {
                    CompoundTag names = tag.getCompound("gtlmodular$mode_names");
                    int accepted = 0;
                    for (String modeKey : names.getAllKeys()) {
                        if (accepted >= MAX_SAVED_MODE_NAMES) {
                            break;
                        }
                        String value = names.getString(modeKey);
                        if (modeKey.isEmpty() || value.isEmpty() || value.length() > MAX_SAVED_NAME_LENGTH) {
                            continue;
                        }
                        this.naming.modeNames.put(modeKey, value);
                        accepted++;
                    }
                }
                if (tag.contains("gtlmodular$locked_name", Tag.TAG_STRING)) {
                    String locked = tag.getString("gtlmodular$locked_name");
                    this.naming.lockedName = locked.length() > MAX_SAVED_NAME_LENGTH ? "" : locked;
                }
                this.naming.playerLocked = tag.getBoolean("gtlmodular$locked_by_player");
                if (tag.contains(NBT_AUTO_NAME, Tag.TAG_STRING)) {
                    String auto = tag.getString(NBT_AUTO_NAME);
                    this.naming.lastAutomaticName = auto.length() > MAX_SAVED_NAME_LENGTH ? "" : auto;
                } else if (this.naming.lockedName.isEmpty()) {
                    String existing = tag.contains("customName", Tag.TAG_STRING) ? tag.getString("customName") : "";
                    this.naming.lastAutomaticName = existing.length() > MAX_SAVED_NAME_LENGTH ? "" : existing;
                } else {
                    this.naming.lastAutomaticName = "";
                }
                this.naming.observedName = this.naming.lastAutomaticName.isEmpty() ? null :
                    this.naming.lastAutomaticName;
            }
        } catch (Throwable failure) {
            this.naming.modeNames.clear();
            this.naming.lockedName = "";
            this.naming.lastAutomaticName = "";
        }
        try {
            if (tag.contains("gtlmodular$pattern_scale", Tag.TAG_INT)) {
                this.patternScale = Math.max(
                    MIN_SCALE,
                    Math.min(MAX_SCALE, tag.getInt("gtlmodular$pattern_scale"))
                );
            }
            if (tag.contains("gtlmodular$pattern_div_scale", Tag.TAG_INT)) {
                this.patternDivScale = Math.max(
                    MIN_SCALE,
                    Math.min(MAX_SCALE, tag.getInt("gtlmodular$pattern_div_scale"))
                );
            }
            if (tag.contains("gtlmodular$foa_mode", Tag.TAG_BYTE)) {
                this.foaMode = tag.getBoolean("gtlmodular$foa_mode");
            }
            if (tag.contains("gtlmodular$foa_multiplier", Tag.TAG_INT)) {
                this.foaMultiplier = Math.max(
                    MIN_FOA_MULTIPLIER,
                    Math.min(
                        MAX_FOA_MULTIPLIER,
                        tag.getInt("gtlmodular$foa_multiplier")
                    )
                );
            }
            if (tag.contains("gtlmodular$output_mode", Tag.TAG_BYTE)) {
                this.isOutputMode = tag.getBoolean("gtlmodular$output_mode");
            }
            rewrittenPatterns = null;
            rewrittenToOriginal.clear();
            rewriteCacheBuilt = false;
            markPatternTableStale("读档设置落盘(片E)");
        } catch (Throwable failure) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 猪咪样板总成：视图改写设置读档失败（已忽略，按默认值）pos={} 原因={}",
                getPos(),
                failure.toString()
            );
        }
        syncCustomNameToMode(activeRecipeTypeIndex);
    }

    @Override
    public Widget createUIWidget() {
        int width = paginationUIManager.getUiWidth();
        int height = paginationUIManager.getUiHeight();
        WidgetGroup group = new WidgetGroup(0, 0, width, height);
        group.addWidget(
            new LabelWidget(
                8,
                2,
                () -> Component.translatable(
                    isOnline() ? "gtceu.gui.me_network.online" : "gtceu.gui.me_network.offline"
                )
                    .getString()
            )
        );
        group.addWidget(
            new AETextInputButtonWidget(width - 78, 2, 70, 10)
                .setText(getCustomName())
                .setOnConfirm(this::onPlayerConfirmedCustomName)
                .setButtonTooltips(Component.translatable("gui.gtceu.rename.desc"))
        );
        MEPatternCatalystUIManager catalystUI = new MEPatternCatalystUIManager(
            group.getSizeWidth() + 4,
            catalystItems,
            catalystFluids,
            cacheRecipeCount,
            slot -> {
                if (!isRemote()) {
                    clearSlotRecipeCache(slot);
                }
            }
        );
        group.waitToAdded(catalystUI);
        group.addWidget(paginationUIManager.createPaginationUI(catalystUI::toggleFor));
        // 透明右键/中键层：必须加在最后（LDLib 从子控件列表末尾往前派点击，末尾 = 最上层）
        group.addWidget(new SlotRightClickOverlay(this, group, width, height));
        return group;
    }

    private static final int PANEL_DOWN_SHIFT = 0;

    private static final Map<ConfiguratorPanel, int[]> PANEL_SHIFT_STATE = new WeakHashMap<>();

    private ConfiguratorPanel lastConfiguratorPanel;

    private void shiftConfiguratorPanelDown(ConfiguratorPanel panel) {
        if (panel == null || PANEL_DOWN_SHIFT == 0) {
            return;
        }
        try {
            synchronized (PANEL_SHIFT_STATE) {
                int[] state = PANEL_SHIFT_STATE.get(panel);
                boolean first = (state == null);
                if (first) {
                    state = new int[] { panel.getSelfPositionY(), 0 };
                    PANEL_SHIFT_STATE.put(panel, state);
                }
                int target = state[0] + PANEL_DOWN_SHIFT;
                if (panel.getSelfPositionY() == target) {
                    return;
                }
                panel.setSelfPositionY(target);
                if (first) {

                } else if (state[1] < 3) {
                    state[1]++;
                }
            }
        } catch (Throwable failure) {

        }
    }

    private static int screenHeightOf(ConfiguratorPanel panel) {
        try {
            return panel.getGui() == null ? -1 : panel.getGui().getScreenHeight();
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private int pageHeight() {
        try {
            return paginationUIManager == null ? -1 : paginationUIManager.getUiHeight();
        } catch (Throwable ignored) {
            return -1;
        }
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        List<IFancyConfigurator> pages = new ArrayList<>();
        pages.add(new ModeScaleConfigurator(this));
        panel.attachConfigurators(pages.toArray(new IFancyConfigurator[0]));
        // 为什么必须"追加在最后、并且在催化剂页**绑好 tab 之后**才挂"：
        // 按 `before + pages.size() - 1` 算出来再 `bindPanel`（现役机原本就是这套算法）；
        try {
            int archiveTabBefore = panel.getTabs().size();
            ArchiveConfigurator archivePage = new ArchiveConfigurator(this);
            panel.attachConfigurators(archivePage);
            List<ConfiguratorPanel.Tab> afterTabs = panel.getTabs();
            archivePage.bindPanel(
                panel,
                afterTabs.size() > archiveTabBefore ? afterTabs.get(archiveTabBefore) : null
            );

        } catch (Throwable failure) {

        }
        // 而它整个构造器/方法体的字节码本机没有留档 ✗）⇒ 所以本类另有两处幂等兜底：
        this.lastConfiguratorPanel = panel;

        // 为什么必须这么做（全部实机实测）：
        try {
            if (FMLEnvironment.dist.isClient()) {
                MEStorageConfiguratorTabLayout.setEnabled(panel, true);
                MEStorageConfiguratorTabLayout.arrange(panel);
            }
        } catch (Throwable failure) {

        }
    }

    private static volatile String gtlmodular$lastPageGeometry = "";

    static void logPageGeometry(
        String tag, Widget page, ConfiguratorPanel panel, ConfiguratorPanel.Tab tab
    ) {
        try {
            int screenH = Minecraft.getInstance().getWindow().getGuiScaledHeight();
            int absY = page.getPositionY();
            int selfY = page.getSelfPositionY();
            int sizeH = page.getSizeHeight();
            int panelY = panel == null ? -9999 : panel.getPositionY();
            Widget parent = page.getParent();
            int parentY = parent == null ? -9999 : parent.getPositionY();
            int tabs = panel == null ? -1 : panel.getTabs().size();
            boolean mine = panel != null && tab != null && panel.getExpanded() == tab;
            String line = String.format(
                "%s 屏幕高=%d 页绝对Y=%d 页selfY=%d 页高=%d 上越界=%d 父层Y=%d 面板Y=%d tab数=%d 本页展开=%s",
                tag,
                screenH,
                absY,
                selfY,
                sizeH,
                Math.max(0, -absY),
                parentY,
                panelY,
                tabs,
                mine
            );
            if (!line.equals(gtlmodular$lastPageGeometry)) {
                gtlmodular$lastPageGeometry = line;
            }
        } catch (Throwable ignored) {}
    }

    static final class ModeScaleConfigurator implements IFancyConfigurator {

        private static final int PAD_Y = 3;
        private static final int SECTION_GAP = 6;
        private static final int ROW_GAP = 3;
        private static final int HEADER_H = 16;
        private static final int HEADER_Y = 4;
        private static final int LABEL_H = 10;
        private static final int ROW_H = 18;
        private static final int CHIP_GAP = 2;
        private static final int CHIP_MIN_W = 26;
        private static final int CHIP_MAX_W = 54;

        private static final int INPUT_MIN_READABLE_W = 62;
        private static final int SLOT_INPUT_X = 28;
        private static final int SLOT_INPUT_W = INPUT_MIN_READABLE_W;
        private static final int SLOT_ASSIGN_X = SLOT_INPUT_X + SLOT_INPUT_W + 2;
        private static final int SLOT_CLEAR_X = SLOT_ASSIGN_X + 34 + 2;
        private static final int SLOT_BTN_W = 34;
        private static final int FOA_TOGGLE_X = 60;
        private static final int FOA_TOGGLE_W = 20;
        private static final int FOA_LABEL_X = 84;
        private static final int FOA_STATE_X = 112;
        private static final int FOA_INPUT_X = 8;
        private static final int FOA_INPUT_W = 48;
        private static final int FOA_ROW_H = ROW_H;
        private static final int ROW_TEXT_OFFSET = (ROW_H - LABEL_H) / 2;
        private static final int FOA_TEXT_OFFSET = (FOA_ROW_H - LABEL_H) / 2;
        private static final int HEADER_TEXT_OFFSET = (HEADER_H - LABEL_H) / 2;
        private static final int BAND_PAD_X = 4;

        private static final int PAGE_WIDTH = 172;
        private static final int BAND_X = 4;
        private static final int BAND_W = PAGE_WIDTH - 8;
        private static final int BAND_BG = 0x33000000;
        private static final int BAND_ACCENT = 0xCC00D5FF;
        private static final int ACCENT_W = 2;
        private static final int BAND_TEXT_X = BAND_X + BAND_PAD_X;
        private static final int BAND_TITLE_X = BAND_TEXT_X + 2;

        private static final int BAND_MODE_Y = HEADER_Y + HEADER_H + SECTION_GAP;
        private static final int BAND_MODE_TITLE_Y = BAND_MODE_Y + PAD_Y;
        private static final int BAND_MODE_ROW_Y = BAND_MODE_TITLE_Y + LABEL_H + ROW_GAP;
        private static final int BAND_MODE_STATE_Y = BAND_MODE_ROW_Y + ROW_H + ROW_GAP;
        private static final int BAND_MODE_H = PAD_Y + LABEL_H + ROW_GAP + ROW_H + ROW_GAP + LABEL_H + PAD_Y;

        private static final int BAND_SCALE_Y = BAND_MODE_Y + BAND_MODE_H + SECTION_GAP;
        private static final int BAND_SCALE_TITLE_Y = BAND_SCALE_Y + PAD_Y;
        private static final int BAND_SCALE_LABEL_Y = BAND_SCALE_TITLE_Y + LABEL_H + ROW_GAP;
        private static final int BAND_SCALE_ROW_Y = BAND_SCALE_LABEL_Y + LABEL_H + ROW_GAP;
        private static final int BAND_SCALE_FOA_Y = BAND_SCALE_ROW_Y + ROW_H + ROW_GAP;
        private static final int BAND_SCALE_H = PAD_Y + LABEL_H + ROW_GAP + LABEL_H + ROW_GAP + ROW_H + ROW_GAP +
            FOA_ROW_H + PAD_Y;

        private static final int PAGE_HEIGHT = BAND_SCALE_Y + BAND_SCALE_H + SECTION_GAP;

        private final List<ButtonWidget> chipWidgets = new ArrayList<>();

        private void refreshChipLabels() {
            for (int i = 0; i < chipWidgets.size(); i++) {
                String lb = (i == machine.getModeCursorIndex() ? "§b§l" : "§7") + modeName(i);
                try {
                    chipWidgets
                        .get(i)
                        .setButtonTexture(
                            new GuiTextureGroup(GuiTextures.BUTTON, new TextTexture(lb))
                        );
                } catch (Throwable ignored) {}
            }
        }

        private final MoltenPatternAssemblyPartMachine machine;

        ModeScaleConfigurator(MoltenPatternAssemblyPartMachine machine) {
            this.machine = machine;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.pattern_assembly.mode_scale.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return new ResourceTexture("gtceu:textures/item/portable_debug_scanner.png");
        }

        @Override
        public List<Component> getTooltips() {
            List<Component> tips = new ArrayList<>(4);
            List<GTRecipeType> types = machine.getAvailableRecipeTypes();
            if (types.isEmpty()) {
                tips.add(Component.translatable("gtlmodular.pattern_assembly.mode.none"));
            } else {
                int index = Math.max(0, Math.min(types.size() - 1, machine.getModeCursorIndex()));
                tips.add(modeComponent(types.get(index)));
            }
            tips.add(
                Component.translatable("gtlmodular.pattern_assembly.mode_scale.tooltip.merge")
            );
            tips.add(
                Component.translatable("gtlmodular.pattern_assembly.mode_scale.tooltip.scale")
            );
            tips.add(Component.translatable("gtlmodular.pattern_assembly.foa.tooltip"));
            return tips;
        }

        @Override
        public Widget createConfigurator() {
            boolean multi = machine.getAvailableRecipeTypes().size() > 1;
            WidgetGroup group = new WidgetGroup(0, 0, PAGE_WIDTH, PAGE_HEIGHT);

            List<GTRecipeType> modeTypes = machine.getAvailableRecipeTypes();
            group.addWidget(
                new ImageWidget(
                    BAND_X, HEADER_Y, BAND_W, HEADER_H, new ColorRectTexture(BAND_BG)
                )
            );
            group.addWidget(
                new ImageWidget(
                    BAND_X,
                    HEADER_Y,
                    ACCENT_W,
                    HEADER_H,
                    new ColorRectTexture(BAND_ACCENT)
                )
            );
            if (modeTypes.size() <= 1) {
                group.addWidget(
                    new LabelWidget(
                        BAND_X + 6, HEADER_Y + HEADER_TEXT_OFFSET, this::modeNameLabel
                    )
                );
            } else {
                int chipCount = modeTypes.size();
                int usableW = BAND_W - 4 - (chipCount - 1) * CHIP_GAP;
                int chipW = Math.max(CHIP_MIN_W, Math.min(CHIP_MAX_W, usableW / chipCount));
                if (chipW * chipCount + CHIP_GAP * (chipCount - 1) > BAND_W - 4) {
                    ButtonWidget prevBtn = new ButtonWidget(
                        BAND_X + 2,
                        HEADER_Y + 1,
                        20,
                        HEADER_H - 2,
                        new GuiTextureGroup(
                            GuiTextures.BUTTON, new TextTexture("\u25c0")
                        ),
                        data -> cycle(data, false)
                    );
                    ButtonWidget nextBtn = new ButtonWidget(
                        BAND_X + BAND_W - 22,
                        HEADER_Y + 1,
                        20,
                        HEADER_H - 2,
                        new GuiTextureGroup(
                            GuiTextures.BUTTON, new TextTexture("\u25b6")
                        ),
                        data -> cycle(data, true)
                    );
                    group.addWidget(
                        new LabelWidget(
                            BAND_X + 26,
                            HEADER_Y + HEADER_TEXT_OFFSET,
                            this::modeNameLabel
                        )
                    );
                    group.addWidget(
                        new LabelWidget(
                            BAND_X + BAND_W - 66,
                            HEADER_Y + HEADER_TEXT_OFFSET,
                            this::modeIndexLabel
                        )
                    );
                    group.addWidget(prevBtn);
                    group.addWidget(nextBtn);
                } else {
                    int active = Math.max(0, Math.min(chipCount - 1, machine.getModeCursorIndex()));
                    for (int i = 0; i < chipCount; i++) {
                        int chipX = BAND_X + 2 + i * (chipW + CHIP_GAP);
                        boolean isActive = i == active;
                        String label = (isActive ? "§b§l" : "§7") + modeName(i);
                        final int target = i;
                        ButtonWidget chip = new ButtonWidget(
                            chipX,
                            HEADER_Y + 1,
                            chipW,
                            HEADER_H - 2,
                            new GuiTextureGroup(
                                GuiTextures.BUTTON, new TextTexture(label)
                            ),
                            data -> selectMode(data, target)
                        );
                        chip.setHoverTooltips(
                            Component.translatable(
                                "gtlmodular.pattern_assembly.mode_scale.chip.tip",
                                modeName(i)
                            )
                        );
                        chipWidgets.add(chip);
                        group.addWidget(chip);
                        {
                            // 旧写法只给"当前项"加一次 ✗ ⇒ 高亮永远不会移动、必须关掉界面重开才看到 ✗
                            group.addWidget(chipUnderline(chipX, chipW).setVisible(isActive));
                        }
                    }
                }
            }

            group.addWidget(
                new ImageWidget(
                    BAND_X,
                    BAND_MODE_Y,
                    BAND_W,
                    BAND_MODE_H,
                    new ColorRectTexture(BAND_BG)
                )
            );
            group.addWidget(
                new ImageWidget(
                    BAND_X,
                    BAND_MODE_Y,
                    ACCENT_W,
                    BAND_MODE_H,
                    new ColorRectTexture(BAND_ACCENT)
                )
            );
            LabelWidget bandModeHeader = new LabelWidget(
                BAND_TITLE_X,
                BAND_MODE_TITLE_Y,
                Component.translatable(
                    "gtlmodular.pattern_assembly.mode_scale.section.mode"
                )
                    .getString()
            );
            group.addWidget(bandModeHeader);

            LabelWidget slotLabel = new LabelWidget(
                BAND_TEXT_X,
                BAND_MODE_ROW_Y + ROW_TEXT_OFFSET,
                Component.translatable(
                    "gtlmodular.pattern_assembly.mode_scale.slot.label"
                )
                    .getString()
            );
            Widget slotInput = new IntInputWidget(
                SLOT_INPUT_X,
                BAND_MODE_ROW_Y,
                SLOT_INPUT_W,
                ROW_H,
                machine::getManualAssignSlot,
                machine::setManualAssignSlot
            )
                .setMin(1)
                .setMax(machine.getCatalystSlotCount())
                .setHoverTooltips(
                    Component.translatable(
                        "gtlmodular.pattern_assembly.mode.manual_slot"
                    )
                );
            group.addWidget(slotLabel);
            group.addWidget(slotInput);

            // 「指定」= 把当前游标模式写进该槽（优先于自动识别，专治产物歧义）；
            Widget assignBtn = new ButtonWidget(
                SLOT_ASSIGN_X,
                BAND_MODE_ROW_Y,
                SLOT_BTN_W,
                ROW_H,
                new GuiTextureGroup(
                    GuiTextures.BUTTON,
                    new TextTexture(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.mode.manual_assign"
                        )
                            .getString()
                    )
                ),
                data -> {
                    if (!machine.isRemote()) {
                        machine.assignManualType(
                            machine.getManualAssignSlot(), false
                        );
                    }
                }
            )
                .setHoverTooltips(
                    Component.translatable(
                        "gtlmodular.pattern_assembly.mode.manual_assign.tip"
                    ),
                    Component.translatable(
                        "gtlmodular.pattern_assembly.mode.manual_rc.tip"
                    )
                );
            Widget clearBtn = new ButtonWidget(
                SLOT_CLEAR_X,
                BAND_MODE_ROW_Y,
                SLOT_BTN_W,
                ROW_H,
                new GuiTextureGroup(
                    GuiTextures.BUTTON,
                    new TextTexture(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.mode.manual_clear"
                        )
                            .getString()
                    )
                ),
                data -> {
                    if (!machine.isRemote()) {
                        machine.assignManualType(
                            machine.getManualAssignSlot(), true
                        );
                    }
                }
            )
                .setHoverTooltips(
                    Component.translatable(
                        "gtlmodular.pattern_assembly.mode.manual_clear.tip"
                    )
                );
            group.addWidget(assignBtn);
            group.addWidget(clearBtn);

            LabelWidget stateLabel = new LabelWidget(BAND_TEXT_X, BAND_MODE_STATE_Y, this::assignStateText);
            group.addWidget(stateLabel);

            group.addWidget(
                new ImageWidget(
                    BAND_X,
                    BAND_SCALE_Y,
                    BAND_W,
                    BAND_SCALE_H,
                    new ColorRectTexture(BAND_BG)
                )
            );
            group.addWidget(
                new ImageWidget(
                    BAND_X,
                    BAND_SCALE_Y,
                    ACCENT_W,
                    BAND_SCALE_H,
                    new ColorRectTexture(BAND_ACCENT)
                )
            );
            group.addWidget(
                new LabelWidget(
                    BAND_TITLE_X,
                    BAND_SCALE_TITLE_Y,
                    Component.translatable("gtlmodular.pattern_assembly.scale.title")
                        .getString()
                )
            );
            group.addWidget(
                new LabelWidget(
                    58,
                    BAND_SCALE_TITLE_Y,
                    Component.translatable(
                        "gtlmodular.pattern_assembly.mode_scale.scale_hint"
                    )
                        .getString()
                )
            );

            group.addWidget(
                new LabelWidget(
                    8,
                    BAND_SCALE_LABEL_Y,
                    Component.translatable(
                        "gtlmodular.pattern_assembly.scale.multiply.label"
                    )
                        .getString()
                )
            );
            group.addWidget(
                new IntInputWidget(
                    8,
                    BAND_SCALE_ROW_Y,
                    48,
                    ROW_H,
                    machine::getPatternScale,
                    machine::setPatternScale
                )
                    .setMin(MIN_SCALE)
                    .setMax(MAX_SCALE)
            );
            group.addWidget(
                new LabelWidget(
                    60,
                    BAND_SCALE_LABEL_Y,
                    Component.translatable("gtlmodular.pattern_assembly.scale.divide.label")
                        .getString()
                )
            );
            group.addWidget(
                new IntInputWidget(
                    60,
                    BAND_SCALE_ROW_Y,
                    48,
                    ROW_H,
                    machine::getPatternDivScale,
                    machine::setPatternDivScale
                )
                    .setMin(MIN_SCALE)
                    .setMax(MAX_SCALE)
            );
            group.addWidget(
                new ButtonWidget(
                    112,
                    BAND_SCALE_ROW_Y,
                    50,
                    ROW_H,
                    new GuiTextureGroup(
                        GuiTextures.BUTTON,
                        new TextTexture(
                            Component.translatable(
                                "gtlmodular.pattern_assembly.scale.apply"
                            )
                                .getString()
                        )
                    ),
                    data -> machine.invalidateRewriteCache()
                )
                    .setHoverTooltips(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.scale.apply.tip"
                        )
                    )
            );

            group.addWidget(
                new ToggleButtonWidget(
                    FOA_TOGGLE_X,
                    BAND_SCALE_FOA_Y,
                    FOA_TOGGLE_W,
                    FOA_ROW_H,
                    GuiTextures.BUTTON_POWER,
                    machine::isFoaModeEnabled,
                    machine::setFoaModeEnabled
                )
                    .setTooltipText("gtlmodular.pattern_assembly.foa")
            );
            group.addWidget(
                new LabelWidget(
                    FOA_LABEL_X,
                    BAND_SCALE_FOA_Y + FOA_TEXT_OFFSET,
                    Component.translatable(
                        "gtlmodular.pattern_assembly.mode_scale.foa.label"
                    )
                        .getString()
                )
            );
            group.addWidget(
                new LabelWidget(
                    FOA_STATE_X, BAND_SCALE_FOA_Y + FOA_TEXT_OFFSET, this::foaStateText
                )
            );
            group.addWidget(
                new IntInputWidget(
                    FOA_INPUT_X,
                    BAND_SCALE_FOA_Y,
                    FOA_INPUT_W,
                    FOA_ROW_H,
                    machine::getFoaPatternOutputMultiplier,
                    machine::setFoaPatternOutputMultiplier
                )
                    .setMin(MIN_FOA_MULTIPLIER)
                    .setMax(MAX_FOA_MULTIPLIER)
                    .setHoverTooltips(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.mode_scale.foa.multiplier.tip"
                        )
                    )
            );

            if (!multi) {
                bandModeHeader.setVisible(false);
                slotLabel.setVisible(false);
                slotInput.setVisible(false);
                assignBtn.setVisible(false);
                clearBtn.setVisible(false);
                stateLabel.setVisible(false);
            }
            return group;
        }

        private static Widget chipUnderline(int x, int w) {
            ImageWidget underline = new ImageWidget(
                x, HEADER_Y + HEADER_H - 3, w, 2, new ColorRectTexture(BAND_ACCENT)
            );
            underline.setActive(false);
            return underline;
        }

        private String foaStateText() {
            boolean on = machine.isFoaModeEnabled();
            return Component.translatable(
                on ? "gtlmodular.pattern_assembly.mode_scale.foa.state.on" :
                    "gtlmodular.pattern_assembly.mode_scale.foa.state.off"
            )
                .getString();
        }

        private void cycle(ClickData data, boolean forward) {
            if (machine.isRemote()) {
                return; // 客户端不推进：服务端推进后会同步回来（避免两侧各推一次 ✗）
            }
            int times = data.isShiftClick ? 5 : 1;
            for (int i = 0; i < times; i++) {
                machine.cycleRecipeType(forward);
            }
        }

        private void selectMode(ClickData data, int target) {
            List<GTRecipeType> types = machine.getAvailableRecipeTypes();
            if (types.size() <= 1 || target < 0 || target >= types.size()) {
                return;
            }
            if (machine.isRemote()) {
                machine.applyModeCursorLocally(target);
                machine.applyModeCursorLocally(target);
                refreshChipLabels();
            } else {
                machine.setRecipeType(target);
            }
        }

        private static Component modeComponent(GTRecipeType type) {
            if (type == null || type.registryName == null) {
                return Component.literal("?");
            }
            String key = type.registryName.toLanguageKey();
            String translated = Component.translatable(key).getString();
            if (translated.isEmpty() || translated.equals(key)) {
                return Component.literal(type.registryName.getPath());
            }
            return Component.literal(translated);
        }

        private String assignStateText() {
            String id = machine.getManualAssignTypeId();
            if (id == null || id.isEmpty()) {
                return Component.translatable("gtlmodular.pattern_assembly.mode.manual_state.none")
                    .getString();
            }
            return Component.translatable(
                "gtlmodular.pattern_assembly.mode.manual_state.assigned",
                recipeTypeName(id)
            )
                .getString();
        }

        private static String recipeTypeName(String typeId) {
            try {
                ResourceLocation id = ResourceLocation.tryParse(typeId);
                if (id != null) {
                    String key = id.toLanguageKey();
                    String translated = Component.translatable(key).getString();
                    if (!translated.isEmpty() && !translated.equals(key)) {
                        return translated;
                    }
                }
            } catch (RuntimeException ignored) {}
            try {
                ResourceLocation id = ResourceLocation.tryParse(typeId);
                return id == null ? typeId : id.getPath();
            } catch (RuntimeException ignored) {
                return typeId;
            }
        }

        private String modeName(int index) {
            List<GTRecipeType> types = machine.getAvailableRecipeTypes();
            if (types.isEmpty()) {
                return "?";
            }
            return modeComponent(types.get(Math.max(0, Math.min(types.size() - 1, index))))
                .getString();
        }

        private String modeNameLabel() {
            List<GTRecipeType> types = machine.getAvailableRecipeTypes();
            if (types.size() <= 1) {
                return "§8" + Component.translatable("gtlmodular.pattern_assembly.mode.none")
                    .getString();
            }
            int index = Math.max(0, Math.min(types.size() - 1, machine.getModeCursorIndex()));
            return "§b§l" + modeName(index);
        }

        private String modeIndexLabel() {
            List<GTRecipeType> types = machine.getAvailableRecipeTypes();
            if (types.size() <= 1) {
                return "";
            }
            int index = Math.max(0, Math.min(types.size() - 1, machine.getModeCursorIndex()));
            return "§8" + (index + 1) + "/" + types.size();
        }
    }

    static final class CatalystAccessConfigurator implements IFancyConfigurator {

        private final MoltenPatternAssemblyPartMachine machine;

        private int shownSlot = -1;

        private WidgetGroup root;
        private MEPatternCatalystUIManager catalystUI;

        private ConfiguratorPanel panel;
        private ConfiguratorPanel.Tab tab;

        /** 面板固定尺寸：不随内容动态变大，避免展开视图顶出屏幕被切掉。 */
        private static final int PAGE_WIDTH = 202;

        private static final int PAGE_CLOSED_HEIGHT = 44;
        private static final int PAGE_OPEN_HEIGHT = 128;

        CatalystAccessConfigurator(MoltenPatternAssemblyPartMachine machine) {
            this.machine = machine;
        }

        void bindPanel(ConfiguratorPanel panel, ConfiguratorPanel.Tab tab) {
            this.panel = panel;
            this.tab = tab;
        }

        private int slotCount() {
            return machine.getCatalystSlotCount();
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.pattern_assembly.catalyst.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return new ItemStackTexture(machine.getDefinition().asStack());
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable("gtlmodular.pattern_assembly.catalyst.title"));
        }

        @Override
        public Widget createConfigurator() {
            int slots = slotCount();
            shownSlot = -1;
            root = new WidgetGroup(0, 0, PAGE_WIDTH, PAGE_OPEN_HEIGHT) {

                @Override
                public void updateScreen() {
                    super.updateScreen();
                    followMachineState();
                }

                @Override
                public void detectAndSendChanges() {
                    super.detectAndSendChanges();
                    followMachineState();
                }
            };
            root.addWidget(
                new LabelWidget(
                    6,
                    4,
                    Component.translatable("gtlmodular.pattern_assembly.catalyst.slot")
                        .getString()
                )
            );
            root.addWidget(
                new IntInputWidget(
                    6,
                    18,
                    74,
                    20,
                    machine::getCatalystViewSlot,
                    machine::setCatalystViewSlot
                )
                    .setMin(1)
                    .setMax(slots)
            );
            root.addWidget(
                new ButtonWidget(86, 18, 110, 20, buttonTexture(false), data -> toggle())
                    .setHoverTexture(buttonTexture(true))
            );

            catalystUI = new MEPatternCatalystUIManager(
                0,
                machine.catalystItems,
                machine.catalystFluids,
                machine.cacheRecipeCount,
                machine::removeSlotFromGTRecipeCache
            );
            catalystUI.setSelfPosition(2, 42);
            catalystUI.setSize(PAGE_WIDTH - 8, PAGE_OPEN_HEIGHT - 48);
            catalystUI.setVisible(false);
            catalystUI.setActive(false);
            root.waitToAdded(catalystUI);
            followMachineState();
            return root;
        }

        private IGuiTexture buttonTexture(boolean hover) {
            TextTexture text = new TextTexture(
                () -> Component.translatable(
                    machine.isCatalystPageOpen() ? "gtlmodular.pattern_assembly.catalyst.close" :
                        "gtlmodular.pattern_assembly.catalyst.open"
                )
                    .getString()
            );
            text.setWidth(114);
            text.setDropShadow(true);
            if (hover) {
                return new GuiTextureGroup(
                    GuiTextures.BUTTON, new ColorRectTexture(0x40FFFFFF), text
                );
            }
            return new GuiTextureGroup(GuiTextures.BUTTON, text);
        }

        private void toggle() {
            machine.setCatalystPageOpen(!machine.isCatalystPageOpen());
        }

        void openSlotFromPattern(int slotIndex) {
            machine.setCatalystViewSlot(slotIndex + 1);
            machine.setCatalystPageOpen(true);
            try {
                if (panel != null && tab != null && panel.getExpanded() != tab) {
                    panel.expandTab(tab);
                }
            } catch (RuntimeException ignored) {}
        }

        private void followMachineState() {
            logPageGeometry("催化剂页@" + machine.getPos().toShortString(), root, panel, tab);
            if (catalystUI == null) {
                return;
            }
            if (!machine.isCatalystPageOpen()) {
                if (catalystUI.isVisible()) {
                    catalystUI.setVisible(false);
                    catalystUI.setActive(false);
                }
                return;
            }
            int want = machine.getCatalystViewSlot();
            if (want != shownSlot) {
                shownSlot = want;
                catalystUI.toggleFor(Math.max(0, want - 1));
                layoutSideBySide();
            }
            if (!catalystUI.isVisible()) {
                catalystUI.setVisible(true);
                catalystUI.setActive(true);
            }
            if (root != null && root.getSizeHeight() != PAGE_OPEN_HEIGHT) {
                root.setSize(PAGE_WIDTH, PAGE_OPEN_HEIGHT);
            }
            if (root != null) {
                logPageGeometry("催化剂页@" + machine.getPos().toShortString(), root, panel, tab);
            }
        }

        private void layoutSideBySide() {
            List<Widget> children = catalystUI.widgets;
            removeCacheCountWidget();
            Widget itemBox = findContainer(children, SlotWidget.class, null);
            Widget fluidBox = findContainer(children, TankWidget.class, itemBox);
            if (itemBox == null || fluidBox == null) {
                return;
            }
            itemBox.setSelfPosition(4, 0);
            fluidBox.setSelfPosition(4 + itemBox.getSizeWidth() + 8, 0);
            if (catalystUI.getSizeWidth() != PAGE_WIDTH - 8 || catalystUI.getSizeHeight() != PAGE_OPEN_HEIGHT - 48) {
                catalystUI.setSize(PAGE_WIDTH - 8, PAGE_OPEN_HEIGHT - 48);
            }
            if (root != null) {
                root.setSize(PAGE_WIDTH, PAGE_OPEN_HEIGHT);
            }
        }

        private void removeCacheCountWidget() {
            if (catalystUI == null) {
                return;
            }
            List<Widget> children = catalystUI.widgets;
            for (int i = children.size() - 1; i >= 0; i--) {
                if (containsIntInput(children.get(i))) {
                    children.remove(i);
                }
            }
        }

        private static boolean containsIntInput(Widget widget) {
            if (widget instanceof IntInputWidget) {
                return true;
            }
            if (widget instanceof WidgetGroup group) {
                for (Widget child : group.widgets) {
                    if (containsIntInput(child)) {
                        return true;
                    }
                }
            }
            return false;
        }

        private static WidgetGroup findContainer(
            List<Widget> widgets, Class<?> slotType, Widget exclude
        ) {
            for (Widget child : widgets) {
                if (child instanceof WidgetGroup group && group != exclude && containsSlot(group, slotType)) {
                    return group;
                }
            }
            return null;
        }

        private static boolean containsSlot(Widget widget, Class<?> slotType) {
            if (slotType.isInstance(widget)) {
                return true;
            }
            if (widget instanceof WidgetGroup group) {
                for (Widget child : group.widgets) {
                    if (containsSlot(child, slotType)) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    private static final class SlotRightClickOverlay extends WidgetGroup {

        private static final int ACTION_ASSIGN_MODE_SLOT = 21;

        private final MoltenPatternAssemblyPartMachine machine;
        private final WidgetGroup base;

        SlotRightClickOverlay(
            MoltenPatternAssemblyPartMachine machine,
            WidgetGroup base,
            int width,
            int height
        ) {
            super(0, 0, width, height);
            this.machine = machine;
            this.base = base;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 1 && button != 2) {
                return false;
            }
            if (button == 1 && handsNotEmpty()) {
                return false;
            }
            int slot = findPatternSlotIndex(base, mouseX, mouseY);
            if (slot < 0) {
                return false;
            }
            if (!Screen.hasShiftDown()) {
                return false;
            }
            writeClientAction(ACTION_ASSIGN_MODE_SLOT, buffer -> buffer.writeVarInt(slot));
            return true;
        }

        @Override
        public void handleClientAction(int id, FriendlyByteBuf buffer) {
            super.handleClientAction(id, buffer);
            if (id != ACTION_ASSIGN_MODE_SLOT) {
                return;
            }
            int slot = buffer.readVarInt();
            machine.setManualAssignSlot(slot + 1);
            machine.assignManualType(slot + 1, false);
        }

        private static boolean handsNotEmpty() {
            try {
                Minecraft minecraft = Minecraft.getInstance();
                return minecraft.player != null && !minecraft.player.containerMenu.getCarried().isEmpty();
            } catch (RuntimeException ignored) {
                return false;
            }
        }

        private static int findPatternSlotIndex(Widget widget, double mouseX, double mouseY) {
            if (widget instanceof AEPatternViewExtendSlotWidget slot) {
                if (!slot.isMouseOverElement(mouseX, mouseY) || slot.getHandler() == null) {
                    return -1;
                }
                return slot.getHandler().getContainerSlot();
            }
            if (widget instanceof WidgetGroup group) {
                for (Widget child : group.widgets) {
                    int found = findPatternSlotIndex(child, mouseX, mouseY);
                    if (found >= 0) {
                        return found;
                    }
                }
            }
            return -1;
        }
    }

    // 纪律：全链路 fail-open；不新增持久化字段；不逐槽刷新 AE（合并到既有 tick 标记）。

    ItemStackTransfer catalystItemInventory(int slot) {
        return slot >= 0 && slot < catalystItems.length ? catalystItems[slot] : null;
    }

    FluidTransferList catalystFluidInventory(int slot) {
        return slot >= 0 && slot < catalystFluids.length ? catalystFluids[slot] : null;
    }

    IGrid catalystGrid() {
        try {
            return getMainNode() == null ? null : getMainNode().getGrid();
        } catch (Throwable ignored) {
            return null;
        }
    }

    IActionSource catalystActionSource() {
        try {
            return IActionSource.ofMachine(getMainNode()::getNode);
        } catch (Throwable ignored) {
            return IActionSource.empty();
        }
    }

    private boolean clearCatalystMarkers(int slot) {
        try {
            return PatternCatalystSupply.pruneStaleMarkers(this, slot, Collections.emptySet());
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean setCatalystSupplied(int slot, boolean supplied) {
        boolean changed = supplied ? catalystSuppliedSlots.add(slot) : catalystSuppliedSlots.remove(slot);
        if (changed) {
            catalystSupplyVersion++;
            catalystFilteredPatterns = null;
            catalystFilterFingerprint = Long.MIN_VALUE;
        }
        return changed;
    }

    private void queueCatalystWarm(int slot) {
        try {
            if (isRemote() || !GTLModularConfig.isPatternAssemblyCatalystAutoSupplyEnabled()) {
                return;
            }
            if (slot < 0 || slot >= patternCapacity()) {
                return;
            }
            if (catalystWarmQueued.size() >= 2048) {
                return;
            }
            catalystRetrySlots.remove(slot);
            if (catalystWarmQueued.add(slot)) {
                catalystWarmSlots.add(slot);
            }
        } catch (Throwable ignored) {}
    }

    private void catalystLoadWarm() {
        try {
            for (int slot = 0; slot < catalystItems.length; slot++) {
                ItemStackTransfer items = catalystItems[slot];
                if (items == null) {
                    continue;
                }
                boolean hasMarker = false;
                for (int i = 0; i < items.getSlots(); i++) {
                    ItemStack stack = items.getStackInSlot(i);
                    if (stack != null && !stack.isEmpty() && GTLItems.VIRTUAL_INGREDIENT.isIn(stack)) {
                        hasMarker = true;
                        break;
                    }
                }
                if (hasMarker) {
                    items.onContentsChanged();
                    queueCatalystWarm(slot);
                }
            }
            // （VERIFICATION M6）。有界：最多 CATALYST_LOAD_WARM_LIMIT 个，避免 640 槽大仓读档卡顿。
            ItemStackTransfer inventory = getPatternInventory();
            if (inventory != null) {
                int queued = 0;
                for (int slot = 0; slot < inventory.getSlots() && queued < CATALYST_LOAD_WARM_LIMIT; slot++) {
                    if (!inventory.getStackInSlot(slot).isEmpty()) {
                        queueCatalystWarm(slot);
                        queued++;
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private void catalystSupplyTick() {
        try {
            if (isRemote() || !GTLModularConfig.isPatternAssemblyCatalystAutoSupplyEnabled()) {
                return;
            }
            if (!catalystLoadWarmDone) {
                catalystLoadWarmDone = true;
                catalystLoadWarm();
            }
            if (++catalystSupplyTicker < PatternCatalystSupply.REFRESH_INTERVAL_TICKS) {
                return;
            }
            catalystSupplyTicker = 0;
            Level level = getLevel();
            ItemStackTransfer inventory = getPatternInventory();
            if (level == null || inventory == null || inventory.getSlots() <= 0) {
                return;
            }
            boolean changed = false;
            int budget = PatternCatalystSupply.REFRESH_BATCH;
            while (budget > 0) {
                Integer slot = catalystWarmSlots.poll();
                if (slot == null) {
                    break;
                }
                catalystWarmQueued.remove(slot);
                int flags = refreshCatalystSlot(slot, inventory, true);
                changed |= (flags & CATALYST_CHANGED) != 0;
                if ((flags & CATALYST_MISSING) != 0) {
                    catalystRetrySlots.add(slot);
                }
                budget--;
            }
            int retries = Math.min(
                budget,
                Math.min(
                    catalystRetrySlots.size(),
                    PatternCatalystSupply.REFRESH_BATCH
                )
            );
            for (int n = 0; n < retries; n++) {
                Integer slot = takeNextCatalystRetrySlot();
                if (slot == null) {
                    break;
                }
                int flags = refreshCatalystSlot(slot, inventory, false);
                changed |= (flags & CATALYST_CHANGED) != 0;
                if ((flags & CATALYST_MISSING) != 0) {
                    catalystRetrySlots.add(slot);
                }
            }
            if (changed) {
                noteCatalystSupplyChanged();
            }
            auditCatalystSuppliedSlots(inventory);
        } catch (Throwable failure) {
            long nowMs = System.currentTimeMillis();
            if (nowMs - lastCatalystWarnTick >= 30_000L) {
                lastCatalystWarnTick = nowMs;
                GTLModular.LOGGER.warn(
                    "[gtlmodular] 库存催化剂巡检异常（已吞掉，不影响机器）：pos={} {}",
                    getPos(),
                    failure.toString()
                );
            }
        }
    }

    private long lastCatalystWarnTick;

    /** 环形取下一个重试槽（用 {@link #catalystRetryCursor} 往后找，绕回再从头；避免固定前 4 个）。 */
    private Integer takeNextCatalystRetrySlot() {
        if (catalystRetrySlots.isEmpty()) {
            return null;
        }
        Integer slot = catalystRetrySlots.higher(catalystRetryCursor);
        if (slot == null) {
            slot = catalystRetrySlots.first();
        }
        catalystRetryCursor = slot;
        catalystRetrySlots.remove(slot);
        return slot;
    }

    private void auditCatalystSuppliedSlots(ItemStackTransfer inventory) {
        if (catalystSuppliedSlots.isEmpty()) {
            catalystAuditCursor = 0;
            return;
        }
        try {
            catalystAuditScratch.clear();
            catalystAuditScratch.addAll(catalystSuppliedSlots);
            int size = catalystAuditScratch.size();
            if (catalystAuditCursor >= size) {
                catalystAuditCursor = 0;
            }
            int audits = Math.min(2, size);
            boolean changed = false;
            for (int i = 0; i < audits; i++) {
                int slot = catalystAuditScratch.get((catalystAuditCursor + i) % size);
                boolean ok = false;
                try {
                    if (slot >= 0 && slot < inventory.getSlots() && !inventory.getStackInSlot(slot).isEmpty()) {
                        IPatternDetails pattern = decodeSlotPattern(slot);
                        GTRecipe recipe = pattern == null ? null : slotCachedRecipe(slot, pattern);
                        if (recipe == null && pattern != null) {
                            recipe = resolveCatalystRecipe(slot, pattern);
                        }
                        ok = pattern != null && recipe != null && PatternCatalystSupply.allSupplied(
                            this, slot, recipe, pattern
                        );
                    }
                } catch (Throwable ignored) {}
                if (!ok) {
                    if (setCatalystSupplied(slot, false)) {
                        changed = true;
                    }
                    catalystWarmQueued.remove(slot);
                    catalystRetrySlots.add(slot);
                }
            }
            catalystAuditCursor = (catalystAuditCursor + audits) % Math.max(1, size);
            if (changed) {
                noteCatalystSupplyChanged();
            }
        } catch (Throwable ignored) {}
    }

    private static final int CATALYST_CHANGED = 1;

    private static final int CATALYST_MISSING = 2;

    private int refreshCatalystSlot(int slot, ItemStackTransfer inventory, boolean allowDetect) {
        try {
            if (slot < 0 || slot >= inventory.getSlots()) {
                return 0;
            }
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack == null || stack.isEmpty()) {
                boolean changed = setCatalystSupplied(slot, false);
                return clearCatalystMarkers(slot) || changed ? CATALYST_CHANGED : 0;
            }
            IPatternDetails pattern = decodeSlotPattern(slot);
            if (pattern == null) {
                return 0;
            }
            GTRecipe recipe = allowDetect ? resolveCatalystRecipe(slot, pattern) : slotCachedRecipe(slot, pattern);
            if (recipe == null) {
                return 0;
            }
            int flags = PatternCatalystSupply.refreshSlot(this, slot, recipe, pattern) ? CATALYST_CHANGED : 0;
            boolean allSupplied = PatternCatalystSupply.missingSuppliers(this, slot, recipe, pattern).isEmpty();
            if (setCatalystSupplied(slot, allSupplied)) {
                flags |= CATALYST_CHANGED;
            }
            if (!allSupplied) {
                flags |= CATALYST_MISSING;
            }
            return flags;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private void applyCatalystSupplyForPush(
        int slot, IPatternDetails pattern, KeyCounter[] inputHolder
    ) {
        try {
            GTRecipe recipe = resolveCatalystRecipe(slot, pattern);
            if (recipe == null) {
                return;
            }
            if (!GTLModularConfig.isPatternAssemblyCatalystAutoSupplyEnabled()) {
                return;
            }
            boolean changed = PatternCatalystSupply.ensureForPush(this, slot, recipe, pattern);
            changed |= PatternCatalystSupply.stripAndRefund(this, recipe, pattern, inputHolder);
            boolean allSupplied = PatternCatalystSupply.missingSuppliers(this, slot, recipe, pattern).isEmpty();
            changed |= setCatalystSupplied(slot, allSupplied);
            if (!allSupplied) {
                catalystRetrySlots.add(slot);
            }
            if (changed) {
                noteCatalystSupplyChanged();
            }
        } catch (Throwable ignored) {}
    }

    GTRecipe resolveCatalystRecipe(int slot, IPatternDetails pattern) {
        if (slot < 0 || pattern == null) {
            return null;
        }
        try {
            GTRecipe cached = slotCachedRecipe(slot, pattern);
            if (cached != null) {
                catalystResolveBackoff.remove(slot);
                applyRecipeCircuitIfNeeded(slot, cached);
                return cached;
            }
            List<GTRecipeType> types = getAvailableRecipeTypes();
            if (types.isEmpty()) {
                return null;
            }
            recipeTypeOfSlot(slot);
            cached = slotCachedRecipe(slot, pattern);
            if (cached != null) {
                catalystResolveBackoff.remove(slot);
                applyRecipeCircuitIfNeeded(slot, cached);
                return cached;
            }
            if (this.lastMatchedSlotRecipe != null && patternIdentityMatches(this.lastMatchedSlotRecipe, pattern)) {
                catalystResolveBackoff.remove(slot);
                applyRecipeCircuitIfNeeded(slot, this.lastMatchedSlotRecipe);
                return this.lastMatchedSlotRecipe;
            }
            Level level = getLevel();
            long now = level == null ? 0L : level.getGameTime();
            Long until = catalystResolveBackoff.get(slot);
            if (until != null && now < until) {
                return null;
            }
            for (GTRecipeType type : types) {
                if (type == null) {
                    continue;
                }
                GTRecipe recipe = uniqueIdentityRecipe(type, pattern, level);
                if (recipe != null) {
                    catalystResolveBackoff.remove(slot);
                    applyRecipeCircuitIfNeeded(slot, recipe);
                    return recipe;
                }
            }
            catalystResolveBackoff.put(slot, now + CATALYST_RESOLVE_BACKOFF_TICKS);
        } catch (Throwable ignored) {}
        return null;
    }

    private List<IPatternDetails> filterCatalystsForAe(List<IPatternDetails> base) {
        if (base == null || base.isEmpty() || isRemote()) {
            return base;
        }
        if (
            !GTLModularConfig.isPatternAssemblyCatalystAutoSupplyEnabled() ||
                !GTLModularConfig.isPatternAssemblyCatalystAeFilterEnabled()
        ) {
            return base;
        }
        if (!isLegacyAeCraftingEngine()) {
            return base;
        }
        try {
            long fingerprint = catalystFilterFingerprintOf() * 31L + catalystSourceFingerprint(base);
            if (catalystFilteredPatterns != null && catalystFilterFingerprint == fingerprint) {
                return catalystFilteredPatterns;
            }
            List<IPatternDetails> filtered = new ArrayList<>(base.size());
            catalystFilterToOriginal.clear();
            boolean any = false;
            boolean incomplete = false;
            for (IPatternDetails pattern : base) {
                IPatternDetails wrapped = pattern;
                try {
                    IPatternDetails original = pattern instanceof PatternCatalystFilter filter ? filter.unwrap() :
                        pattern;
                    Integer slot = getSlotIndexForPattern(original);
                    if (slot != null && slot >= 0 && catalystSuppliedSlots.contains(slot)) {
                        GTRecipe recipe = slotCachedRecipe(slot, original);
                        if (recipe == null) {
                            incomplete = true;
                        } else {
                            Set<AEKey> keys = PatternCatalystSupply.collectCatalystKeys(recipe, original)
                                .keySet();
                            if (
                                !keys.isEmpty() && PatternCatalystSupply.allSupplied(
                                    this, slot, recipe, original
                                )
                            ) {
                                IPatternDetails candidate = PatternCatalystFilter.wrap(original, keys, getLevel());
                                if (candidate != null && candidate != original) {
                                    wrapped = candidate;
                                    any = true;
                                    catalystFilterToOriginal.put(candidate, original);
                                }
                            }
                        }
                    }
                } catch (Throwable ignored) {}
                filtered.add(wrapped);
            }
            catalystFilteredPatterns = any ? filtered : base;
            catalystFilterFingerprint = incomplete ? Long.MIN_VALUE : fingerprint;
            return catalystFilteredPatterns;
        } catch (Throwable ignored) {
            return base;
        }
    }

    private static boolean isLegacyAeCraftingEngine() {
        try {
            ConfigHolder holder = ConfigHolder.INSTANCE;
            if (holder == null || holder.ae == null) {
                return false;
            }
            return holder.ae.ae2CraftingEngine == AECraftingEngine.LEGACY;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private long catalystFilterFingerprintOf() {
        long h = 17L + patternTableVersion * 31L + catalystSupplyVersion * 131L;
        try {
            h = h * 31L + catalystSuppliedSlots.hashCode();
        } catch (Throwable ignored) {}
        return h;
    }

    private static long catalystSourceFingerprint(List<IPatternDetails> base) {
        long h = 7L;
        if (base != null) {
            for (IPatternDetails pattern : base) {
                h = h * 31L + (pattern == null ? 0 : pattern.hashCode());
            }
        }
        return h;
    }

    /** 催化剂供给状态变了：让 AE 样板表缓存失效，并在下一 tick 由既有通道通知 AE 重新取样板。 */
    private void noteCatalystSupplyChanged() {
        catalystSupplyVersion++;
        catalystFilteredPatterns = null;
        catalystFilterFingerprint = Long.MIN_VALUE;
        catalystFilterToOriginal.clear();
        if (!GTLModularConfig.isPatternAssemblyCatalystAeFilterEnabled()) {
            return;
        }
        markPatternTableStale("催化剂供给变化");
    }

    private void invalidateCatalystCaches() {
        catalystSupplyVersion++;
        patternTableVersion++;
        catalystFilteredPatterns = null;
        catalystFilterFingerprint = Long.MIN_VALUE;
        catalystFilterToOriginal.clear();
        catalystWarmSlots.clear();
        catalystWarmQueued.clear();
        catalystRetrySlots.clear();
        catalystSuppliedSlots.clear();
        clearAllAutoCircuits();
    }

    private void applyRecipeCircuitIfNeeded(int slot, GTRecipe recipe) {
        if (!AUTO_CIRCUIT_FROM_RECIPE || recipe == null || isRemote()) {
            return;
        }
        try {
            if (slot < 0 || slot >= getInternalSlotCount()) {
                return;
            }
            if (recipeCircuitIsConsumed(recipe)) {
                return;
            }
            int circuit = circuitOfRecipe(recipe);
            if (circuit <= 0) {
                return;
            }
            var internal = getInternalSlotOrNull(slot);
            if (internal == null || internal.getCacheManager() == null) {
                return;
            }
            var cache = internal.getCacheManager();
            int current = cache.getCircuitCache();
            if (current == circuit) {
                // **不记成我们的台账**（否则归档收尾的 clearAllAutoCircuits 会把合法来源误清）。
                return;
            }
            if (current > 0) {
                Integer ours = autoCircuitSlots.get(slot);
                if (ours == null || ours != current) {
                    return;
                }
            }
            if (getRealPatternHelper().haveSharedPatternCircuit()) {
                return;
            }
            cache.setCircuitCache(circuit);
            autoCircuitSlots.put(slot, circuit);
        } catch (Throwable ignored) {}
    }

    private void backfillSlotCircuits() {
        if (circuitBackfillDone || isRemote()) {
            return;
        }
        ItemStackTransfer inventory = getPatternInventory();
        if (inventory == null) {
            circuitBackfillDone = true;
            return;
        }
        int capacity = Math.min(getInternalSlotCount(), inventory.getSlots());
        if (capacity <= 0) {
            circuitBackfillDone = true;
            return;
        }
        int budget = CIRCUIT_BACKFILL_PER_TICK;
        while (budget-- > 0) {
            if (circuitBackfillCursor >= capacity) {
                circuitBackfillCursor = 0;
                circuitBackfillDone = true;
                break;
            }
            restoreSlotCircuitFromPattern(circuitBackfillCursor++);
        }
    }

    private boolean restoreSlotCircuitFromPattern(int slot) {
        try {
            ItemStackTransfer inventory = getPatternInventory();
            if (inventory == null || slot < 0 || slot >= inventory.getSlots()) {
                return false;
            }
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty()) {
                return false;
            }
            var internal = getInternalSlotOrNull(slot);
            if (internal == null || internal.getCacheManager() == null) {
                return false;
            }
            if (internal.getCacheManager().getCircuitCache() > 0) {
                return false;
            }
            Level level = getLevel();
            if (level == null) {
                return false;
            }
            int[] captured = new int[] { 0 };
            getRealPatternHelper()
                .processPatternWithCircuit(
                    stack,
                    value -> captured[0] = value == null ? 0 : value,
                    level,
                    IDENTITY_KEEP_ALL_OUTPUTS
                );
            if (captured[0] <= 0) {
                return false;
            }
            internal.getCacheManager().setCircuitCache(captured[0]);
            autoCircuitSlots.put(slot, captured[0]);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static int circuitOfRecipe(GTRecipe recipe) {
        if (recipe == null) {
            return -1;
        }
        int found = -1;
        try {
            for (Content content : recipe.getInputContents(ItemRecipeCapability.CAP)) {
                if (content == null || content.content == null) {
                    continue;
                }
                Ingredient ingredient = ItemRecipeCapability.CAP.of(content.content);
                if (ingredient == null || ingredient.isEmpty()) {
                    continue;
                }
                for (ItemStack stack : ingredient.getItems()) {
                    if (stack == null || stack.isEmpty() || !IntCircuitBehaviour.isIntegratedCircuit(stack)) {
                        continue;
                    }
                    int value = IntCircuitBehaviour.getCircuitConfiguration(stack);
                    if (value <= 0) {
                        continue;
                    }
                    if (found < 0) {
                        found = value;
                    } else if (found != value) {
                        return -1;
                    }
                }
            }
        } catch (Throwable ignored) {
            return -1;
        }
        return found;
    }

    private static boolean recipeCircuitIsConsumed(GTRecipe recipe) {
        if (recipe == null) {
            return false;
        }
        try {
            for (Content content : recipe.getInputContents(ItemRecipeCapability.CAP)) {
                if (content == null || content.content == null || content.chance <= 0) {
                    continue;
                }
                Ingredient ingredient = ItemRecipeCapability.CAP.of(content.content);
                if (ingredient == null || ingredient.isEmpty()) {
                    continue;
                }
                for (ItemStack stack : ingredient.getItems()) {
                    if (stack != null && !stack.isEmpty() && IntCircuitBehaviour.isIntegratedCircuit(stack)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            return false;
        }
        return false;
    }

    private void clearAutoCircuit(int slot) {
        Integer ours = autoCircuitSlots.remove(slot);
        if (ours == null) {
            return;
        }
        try {
            var internal = getSlotInternalOrNull(slot);
            if (internal == null || internal.getCacheManager() == null) {
                return;
            }
            if (internal.getCacheManager().getCircuitCache() == ours) {
                internal.getCacheManager().clearCircuitCache();
            }
        } catch (Throwable ignored) {}
    }

    private MEPatternBufferPartMachineBase.InternalSlot getSlotInternalOrNull(int slot) {
        try {
            if (slot < 0 || slot >= getInternalSlotCount()) {
                return null;
            }
            return getInternalSlot(slot);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void clearAllAutoCircuits() {
        for (Integer slot : new ArrayList<>(autoCircuitSlots.keySet())) {
            clearAutoCircuit(slot);
        }
        autoCircuitSlots.clear();
    }

    public static String tierName(int tier) {
        return switch (tier) {
            case 2 -> "MV";
            case 3 -> "HV";
            case 4 -> "EV";
            case 5 -> "IV";
            case 6 -> "LuV";
            case 7 -> "ZPM";
            case 8 -> "UV";
            case 9 -> "UHV";
            case 10 -> "UEV";
            case 11 -> "UIV";
            default -> String.valueOf(tier);
        };
    }

    static final class ArchiveConfigurator implements IFancyConfigurator {

        private static final int PAGE_WIDTH = 172;
        private static final int PAGE_HEIGHT = 84;

        private static final int PAGE_CLOSED_HEIGHT = 44;

        private static final double FIND_PLAYER_RADIUS = 8.0D;

        private final MoltenPatternAssemblyPartMachine machine;

        private WidgetGroup root;

        private ConfiguratorPanel panel;
        private ConfiguratorPanel.Tab tab;

        ArchiveConfigurator(MoltenPatternAssemblyPartMachine machine) {
            this.machine = machine;
        }

        void bindPanel(ConfiguratorPanel panel, ConfiguratorPanel.Tab tab) {
            this.panel = panel;
            this.tab = tab;
        }

        private void followExpanded() {
            if (root == null) {
                return;
            }
            logPageGeometry("归档页@" + machine.getPos().toShortString(), root, panel, tab);
        }

        @Override
        public Component getTitle() {
            return Component.translatable("gtlmodular.pattern_assembly.archive.title");
        }

        @Override
        public IGuiTexture getIcon() {
            return new ResourceTexture("gtlcore:textures/item/me_pattern_buffer_copy.png");
        }

        @Override
        public List<Component> getTooltips() {
            return List.of(Component.translatable("gtlmodular.pattern_assembly.archive.title"));
        }

        @Override
        public Widget createConfigurator() {
            WidgetGroup group = new WidgetGroup(0, 0, PAGE_WIDTH, PAGE_HEIGHT) {

                @Override
                public void updateScreen() {
                    super.updateScreen();
                    followExpanded();
                }

                @Override
                public void detectAndSendChanges() {
                    super.detectAndSendChanges();
                    followExpanded();
                }
            };
            this.root = group;
            group.addWidget(
                new ButtonWidget(
                    4,
                    4,
                    74,
                    16,
                    new GuiTextureGroup(
                        GuiTextures.BUTTON,
                        new TextTexture(
                            Component.translatable(
                                "gtlmodular.pattern_assembly.archive.copy"
                            )
                                .getString()
                        )
                    ),
                    data -> doCopy()
                )
                    .setHoverTooltips(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.archive.copy.tip"
                        )
                    )
            );
            group.addWidget(
                new ButtonWidget(
                    82,
                    4,
                    74,
                    16,
                    new GuiTextureGroup(
                        GuiTextures.BUTTON,
                        new TextTexture(
                            Component.translatable(
                                "gtlmodular.pattern_assembly.archive.cut"
                            )
                                .getString()
                        )
                    ),
                    data -> doCut()
                )
                    .setHoverTooltips(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.archive.cut.tip"
                        )
                    )
            );

            group.addWidget(
                new ButtonWidget(
                    4,
                    24,
                    74,
                    16,
                    new GuiTextureGroup(
                        GuiTextures.BUTTON,
                        new TextTexture(
                            Component.translatable(
                                "gtlmodular.pattern_assembly.archive.paste"
                            )
                                .getString()
                        )
                    ),
                    data -> doPaste()
                )
                    .setHoverTooltips(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.archive.paste.tip"
                        )
                    )
            );
            group.addWidget(
                new ButtonWidget(
                    82,
                    24,
                    74,
                    16,
                    new GuiTextureGroup(
                        GuiTextures.BUTTON,
                        new TextTexture(
                            Component.translatable(
                                "gtlmodular.pattern_assembly.archive.clear"
                            )
                                .getString()
                        )
                    ),
                    data -> doClearTool()
                )
                    .setHoverTooltips(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.archive.clear.tip"
                        )
                    )
            );

            group.addWidget(
                new ButtonWidget(
                    4,
                    46,
                    74,
                    16,
                    new GuiTextureGroup(
                        GuiTextures.BUTTON,
                        new TextTexture(this::settingsToggleText)
                    ),
                    data -> toggleSettings()
                )
                    .setHoverTooltips(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.archive.include_settings.tip"
                        )
                    )
            );
            group.addWidget(
                new ButtonWidget(
                    82,
                    46,
                    74,
                    16,
                    new GuiTextureGroup(
                        GuiTextures.BUTTON,
                        new TextTexture(this::nameToggleText)
                    ),
                    data -> toggleName()
                )
                    .setHoverTooltips(
                        Component.translatable(
                            "gtlmodular.pattern_assembly.archive.include_name.tip"
                        )
                    )
            );

            // 84/96/108，那次改动随本轮回滚一并作废）。
            group.addWidget(new LabelWidget(4, 64, this::machineLineText));
            group.addWidget(new LabelWidget(4, 100, this::toolLineText));
            return group;
        }

        private void doCopy() {
            try {
                ServerPlayer player = findPlayer();
                ItemStack stack = heldTool(player);
                if (stack == null || player == null) {

                    return;
                }
                LazyPatternArchiveApi.copyFrom(machine, stack, player).tell(player);
            } catch (Throwable failure) {

            }
        }

        private void doCut() {
            try {
                ServerPlayer player = findPlayer();
                ItemStack stack = heldTool(player);
                if (stack == null || player == null) {

                    return;
                }
                LazyPatternArchiveApi.cutFrom(machine, stack, player).tell(player);
            } catch (Throwable failure) {

            }
        }

        private void doPaste() {
            try {
                ServerPlayer player = findPlayer();
                ItemStack stack = heldTool(player);
                if (stack == null || player == null) {

                    return;
                }
                LazyPatternArchiveApi.pasteInto(machine, stack, player).tell(player);
            } catch (Throwable failure) {

            }
        }

        private void doClearTool() {
            try {
                ServerPlayer player = findPlayer();
                ItemStack stack = heldTool(player);
                if (stack == null || player == null) {
                    return;
                }
                int before = LazyPatternArchiveApi.archivePatternCount(stack);
                LazyPatternArchiveApi.clearArchive(stack);
                LazyPatternArchiveApi.tellKey(
                    player, "gtlmodular.pattern_assembly.archive.cleared", before
                );
            } catch (Throwable failure) {

            }
        }

        private void toggleSettings() {
            if (machine.isRemote()) {
                return;
            }
            machine.setArchiveIncludeSettings(!machine.isArchiveIncludeSettings());
        }

        private void toggleName() {
            if (machine.isRemote()) {
                return;
            }
            machine.setArchiveIncludeName(!machine.isArchiveIncludeName());
        }

        private void togglePlaceMode() {}

        private String heldText() {
            ItemStack stack = heldTool(findPlayer());
            if (stack == null) {
                return Component.translatable("gtlmodular.pattern_assembly.archive.no_tool")
                    .getString();
            }
            int count = LazyPatternArchiveApi.archivePatternCount(stack);
            if (count <= 0) {
                return Component.translatable("gtlmodular.pattern_assembly.archive.tool_empty")
                    .getString();
            }
            return Component.translatable("gtlmodular.pattern_assembly.archive.tool_count", count)
                .getString();
        }

        private String settingsToggleText() {
            return Component.translatable(
                "gtlmodular.pattern_assembly.archive.include_settings",
                onOff(machine.isArchiveIncludeSettings())
            )
                .getString();
        }

        private String nameToggleText() {
            return Component.translatable(
                "gtlmodular.pattern_assembly.archive.include_name",
                onOff(machine.isArchiveIncludeName())
            )
                .getString();
        }

        private String placeToggleText() {
            return Component.translatable(
                machine.isArchiveAlignSlots() ? "gtlmodular.pattern_assembly.archive.place.align" :
                    "gtlmodular.pattern_assembly.archive.place.append"
            )
                .getString();
        }

        private static String onOff(boolean value) {
            return Component.translatable(
                value ? "gtlmodular.pattern_assembly.archive.on" : "gtlmodular.pattern_assembly.archive.off"
            )
                .getString();
        }

        private String machineLineText() {
            int[] summary = machine.archiveSummary();
            if (summary[0] <= 0) {
                return Component.translatable("gtlmodular.pattern_assembly.archive.machine_empty")
                    .getString();
            }
            return Component.translatable(
                "gtlmodular.pattern_assembly.archive.machine_line",
                summary[0],
                summary[1],
                summary[2]
            )
                .getString();
        }

        private String toolLineText() {
            ItemStack stack = heldTool(findPlayer());
            if (stack == null) {
                return "";
            }
            int count = LazyPatternArchiveApi.archivePatternCount(stack);
            if (count <= 0) {
                return "";
            }
            String source = LazyPatternArchiveApi.archiveSource(stack);
            if (source.isEmpty()) {
                return Component.translatable(
                    "gtlmodular.pattern_assembly.archive.tool_count", count
                )
                    .getString();
            }
            return Component.translatable(
                "gtlmodular.pattern_assembly.archive.tool_source", count, source
            )
                .getString();
        }

        private ServerPlayer findPlayer() {
            try {
                Level level = machine.getLevel();
                if (level == null || level.isClientSide || machine.getPos() == null) {
                    return null;
                }
                ServerLevel serverLevel = level.getServer() == null ? null :
                    level.getServer().getLevel(level.dimension());
                if (serverLevel == null) {
                    return null;
                }
                Vec3 center = Vec3.atCenterOf(machine.getPos());
                Player nearest = serverLevel.getNearestPlayer(
                    center.x, center.y, center.z, FIND_PLAYER_RADIUS, false
                );
                if (nearest instanceof ServerPlayer serverPlayer) {
                    return serverPlayer;
                }
                // 兜底：世界里只有一个人时也让他能用（否则"没反应"会被当成 bug）
                List<ServerPlayer> players = level.getServer() == null ? Collections.emptyList() :
                    level.getServer().getPlayerList().getPlayers();
                return players.isEmpty() ? null : players.get(0);
            } catch (Throwable ignored) {
                return null;
            }
        }

        private ItemStack heldTool(ServerPlayer player) {
            if (player == null) {
                return null;
            }
            try {
                if (isArchiveTool(player.getMainHandItem())) {
                    return player.getMainHandItem();
                }
                if (isArchiveTool(player.getOffhandItem())) {
                    return player.getOffhandItem();
                }
                for (ItemStack stack : player.getInventory().items) {
                    if (isArchiveTool(stack)) {
                        return stack;
                    }
                }
                return null;
            } catch (Throwable ignored) {
                return null;
            }
        }

        private static boolean isArchiveTool(ItemStack stack) {
            return stack != null && !stack.isEmpty() && stack.getItem() instanceof PatternArchiveItem;
        }
    }
}
