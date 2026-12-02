package com.gtlmodular.common.machine;

import com.gregtechceu.gtceu.api.block.ICoilType;
import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IDisplayUIMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.CoilWorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.misc.EnergyContainerList;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.ForgeRegistries;

import appeng.items.tools.powered.WirelessTerminalItem;
import com.gtlmodular.common.ae.AeWirelessBroadcast;
import com.gtlmodular.common.data.host.ModulePreviewSlots;
import com.gtlmodular.common.data.host.MoltenModuleHostPattern;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import org.gtlcore.gtlcore.api.machine.multiblock.IModularMachineHost;
import org.gtlcore.gtlcore.api.machine.multiblock.IModularMachineModule;
import org.gtlcore.gtlcore.utils.datastructure.ModuleRenderInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MoltenModuleHostMachine extends CoilWorkableElectricMultiblockMachine
    implements IDisplayUIMachine, IModularMachineHost<MoltenModuleHostMachine>, IMachineLife {

    /** 自带同步字段（线圈温度/线圈格数）必须挂到自己的 ManagedFieldHolder 上才会同步到客户端。 */
    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        MoltenModuleHostMachine.class, WorkableMultiblockMachine.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    @DescSynced
    private int syncedCoilTemperature;

    @DescSynced
    private int syncedCoilCellCount;

    @DescSynced
    private String syncedCoilName = "";

    /** 混放时的「线圈格构成」文案（服务端算好，客户端直接显示，避免两边口径不一致）。 */
    @DescSynced
    private String syncedCoilBreakdown = "";

    public int getSyncedCoilTemperature() {
        return syncedCoilTemperature;
    }

    public int getSyncedCoilCellCount() {
        return syncedCoilCellCount;
    }

    public String getSyncedCoilName() {
        return syncedCoilName;
    }

    public String getSyncedCoilBreakdown() {
        return syncedCoilBreakdown;
    }

    private static final int FULL_R = 96;
    private static final int FULL_VER = 64;

    /** 界面刷新时的快速补连半径（避免每 3 秒全楼扫一次）。 */
    private static final int QUICK_R = 48;

    private static final int QUICK_VER = 32;

    private final Set<IModularMachineModule<MoltenModuleHostMachine, ?>> modules = new LinkedHashSet<>();

    private long lastRescanTick = -1;

    private final AeWirelessBroadcast aeWireless;

    @DescSynced
    private String aeBroadcastStatus = "";

    @DescSynced
    private int aeBroadcastLinks;

    public MoltenModuleHostMachine(IMachineBlockEntity holder) {
        super(holder);
        this.aeWireless = new AeWirelessBroadcast(this);
    }

    public void setAeBroadcastStatus(String status, int links) {
        String text = status == null ? "" : status;
        if (!text.equals(this.aeBroadcastStatus)) {
            this.aeBroadcastStatus = text;
        }
        if (links != this.aeBroadcastLinks) {
            this.aeBroadcastLinks = links;
        }
    }

    public String getAeBroadcastStatus() {
        return aeBroadcastStatus;
    }

    public int getAeBroadcastLinks() {
        return aeBroadcastLinks;
    }

    public void onModuleConnected(IModularMachineModule<MoltenModuleHostMachine, ?> module) {
        aeWireless.onModuleChanged();
    }

    public void onModuleDisconnected(IModularMachineModule<MoltenModuleHostMachine, ?> module) {
        aeWireless.onModuleChanged();
    }

    public AeWirelessBroadcast getAeWirelessBroadcast() {
        return aeWireless;
    }

    // ---------- 自定义 RecipeLogic：主机不搜配方，避免「配方失败原因」 ----------

    private static final class HostRecipeLogic extends RecipeLogic {

        private final MoltenModuleHostMachine host;

        HostRecipeLogic(MoltenModuleHostMachine host) {
            super(host);
            this.host = host;
        }

        @Override
        public void serverTick() {
            host.tickDrawWindow();
            host.tickCoilRefresh();
            host.aeWireless.tick();
            RecipeLogic.Status target;
            if (!isWorkingEnabled()) {
                target = RecipeLogic.Status.SUSPEND;
            } else {
                target = host.hasActiveModules() ? RecipeLogic.Status.WORKING : RecipeLogic.Status.IDLE;
            }
            setStatus(target);
        }

        @Override
        public void updateSound() {}
    }

    @Override
    protected RecipeLogic createRecipeLogic(Object... args) {
        return new HostRecipeLogic(this);
    }

    private EnergyContainerList energy() {
        return isFormed() ? getEnergyContainer() : null;
    }

    public long getTotalStoredEU() {
        EnergyContainerList e = energy();
        return e == null ? 0 : e.getEnergyStored();
    }

    public long getTotalCapacityEU() {
        EnergyContainerList e = energy();
        return e == null ? 0 : e.getEnergyCapacity();
    }

    public long getMaxInputVoltage() {
        EnergyContainerList e = energy();
        return e == null ? 0 : e.getInputVoltage();
    }

    @DescSynced
    private long syncedModuleDrawPerTick;

    private long drawAccumulator;
    private long drawWindowSecond = Long.MIN_VALUE;

    public long getModuleDrawPerTick() {
        return syncedModuleDrawPerTick;
    }

    private void tickDrawWindow() {
        Level lv = getLevel();
        if (lv == null || lv.isClientSide) {
            return;
        }
        long second = lv.getGameTime() / 20L;
        if (second != drawWindowSecond) {
            if (drawWindowSecond != Long.MIN_VALUE) {
                syncedModuleDrawPerTick = drawAccumulator / 20L;
            }
            drawAccumulator = 0L;
            drawWindowSecond = second;
        }
    }

    public boolean consumeEU(long amount) {
        if (amount <= 0) {
            return true;
        }
        EnergyContainerList e = energy();
        if (e == null || e.getEnergyStored() < amount) {
            return false;
        }
        e.changeEnergy(-amount);
        return true;
    }

    public boolean requestEnergy(long amount) {
        if (amount <= 0) {
            return true;
        }
        Level lv = getLevel();
        if (lv == null || lv.isClientSide || !isFormed() || !isWorkingEnabled()) {
            return false;
        }
        boolean ok = consumeEU(amount);
        if (ok && !lv.isClientSide) {
            drawAccumulator += amount;
        }
        return ok;
    }

    /** 判定为「线圈格」的世界坐标（成形时从判定上下文取出并持久化，客户端靠 NBT 拿到同一份）。 */
    private final List<BlockPos> coilCells = new ArrayList<>();

    private ICoilType liveCoilType;
    private long liveCoilTick = -1L;
    private String coilBreakdown = "";

    private void captureCoilCells() {
        coilCells.clear();
        Object o = getMultiblockState().getMatchContext().get(MoltenModuleHostPattern.COIL_CELLS_KEY);
        if (o instanceof List<?> list) {
            for (Object p : list) {
                if (p instanceof BlockPos bp) {
                    coilCells.add(bp);
                }
            }
        }
        coilCells.sort(Comparator.comparingLong(BlockPos::asLong));
        liveCoilType = null;
        liveCoilTick = -1L;
    }

    @Override
    public ICoilType getCoilType() {
        Level lv = getLevel();
        if (lv == null) {
            return super.getCoilType();
        }
        if (coilCells.isEmpty()) {
            if (!isFormed()) {
                return super.getCoilType();
            }
            captureCoilCells();
            if (coilCells.isEmpty()) {
                return super.getCoilType();
            }
        }
        long t = lv.getGameTime();
        if (liveCoilType != null && liveCoilTick >= 0 && t - liveCoilTick < 20L) {
            return liveCoilType;
        }
        liveCoilTick = t;
        Map<ICoilType, Integer> counts = new LinkedHashMap<>();
        for (BlockPos p : coilCells) {
            if (!lv.isLoaded(p)) {
                continue;
            }
            ICoilType c = MoltenModuleHostPattern.coilOf(lv.getBlockState(p));
            if (c != null) {
                counts.merge(c, 1, Integer::sum);
            }
        }
        ICoilType best = null;
        int bestCount = -1;
        for (Map.Entry<ICoilType, Integer> e : counts.entrySet()) {
            int n = e.getValue();
            if (
                n > bestCount ||
                    (n == bestCount && best != null && e.getKey().getCoilTemperature() > best.getCoilTemperature())
            ) {
                best = e.getKey();
                bestCount = n;
            }
        }
        if (best != null) {
            liveCoilType = best;
            StringBuilder sb = new StringBuilder();
            int shown = 0;
            for (Map.Entry<ICoilType, Integer> e : counts.entrySet()) {
                if (shown++ >= 3) {
                    sb.append("｜…");
                    break;
                }
                if (sb.length() > 0) {
                    sb.append("｜");
                }
                sb.append(coilLocalizedName(e.getKey()))
                    .append(' ')
                    .append(e.getValue())
                    .append(" 格");
            }
            coilBreakdown = sb.toString();
            if (!lv.isClientSide) {
                syncedCoilTemperature = best.getCoilTemperature();
                syncedCoilCellCount = coilCells.size();
                syncedCoilName = best.getName() == null ? "" : best.getName();
                syncedCoilBreakdown = coilBreakdown;
            }
        }
        return liveCoilType != null ? liveCoilType : super.getCoilType();
    }

    public int getCoilCellCount() {
        return coilCells.size();
    }

    private long lastCoilRecoveryTick = -1L;
    private boolean coilCellsMissingWarned;

    private void tickCoilRefresh() {
        Level lv = getLevel();
        if (lv == null || lv.isClientSide || !isFormed()) {
            return;
        }
        if (coilCells.isEmpty()) {
            long now = lv.getGameTime();
            if (lastCoilRecoveryTick < 0L || now - lastCoilRecoveryTick >= 20L) {
                lastCoilRecoveryTick = now;
                captureCoilCells();
                if (coilCells.isEmpty()) {
                    warnCoilCellsMissingOnce();
                }
            }
            return;
        }
        getCoilType();
    }

    private void warnCoilCellsMissingOnce() {
        if (coilCellsMissingWarned) {
            return;
        }
        coilCellsMissingWarned = true;
    }

    public String getCoilBreakdown() {
        return coilBreakdown;
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        long[] packed = new long[coilCells.size()];
        for (int i = 0; i < packed.length; i++) {
            packed[i] = coilCells.get(i).asLong();
        }
        tag.putLongArray("GTLModularCoilCells", packed);
        // 避免将来实现 IDropSaveMachine 时把 WAP 坐标带进物品、再放到别的维度串网。
        if (!forDrop) {
            aeWireless.save(tag);
        }
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        coilCells.clear();
        for (long l : tag.getLongArray("GTLModularCoilCells")) {
            coilCells.add(BlockPos.of(l));
        }
        liveCoilType = null;
        liveCoilTick = -1L;
        aeWireless.load(tag);
    }

    public int getCoilTemperature() {
        ICoilType coil = getCoilType();
        return coil == null ? 0 : coil.getCoilTemperature();
    }

    public static final int DISCOUNT_BASE_TEMP = 5400;
    public static final int DISCOUNT_STEP_TEMP = 240;
    public static final double DISCOUNT_STEP = 0.01D;
    public static final double DISCOUNT_CAP = 0.50D;

    public static double discountForTemperature(int temp) {
        if (temp <= DISCOUNT_BASE_TEMP) {
            return 0.0D;
        }
        return Math.min(
            DISCOUNT_CAP,
            (temp - DISCOUNT_BASE_TEMP) / (double) DISCOUNT_STEP_TEMP * DISCOUNT_STEP
        );
    }

    public static int discountPercentForTemperature(int temp) {
        return (int) Math.round(discountForTemperature(temp) * 100.0D);
    }

    public double getModuleEnergyDiscount() {
        return discountForTemperature(getCoilTemperature());
    }

    @Override
    public Set<IModularMachineModule<MoltenModuleHostMachine, ?>> getModuleSet() {
        return modules;
    }

    public boolean hasActiveModules() {
        for (IModularMachineModule<MoltenModuleHostMachine, ?> m : modules) {
            if (!m.isFormed()) {
                continue;
            }
            if (m instanceof IRecipeLogicMachine rlm) {
                RecipeLogic logic = rlm.getRecipeLogic();
                if (logic != null && logic.isWorking()) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public BlockPos[] getModuleScanPositions() {
        return new BlockPos[0];
    }

    private void scanModules(int r, int ver) {
        Level lv = getLevel();
        if (!(lv instanceof ServerLevel serverLevel)) {
            return;
        }
        if (exceedsModuleLimit()) {
            return;
        }
        BlockPos c = getPos();
        int cx = c.getX(), cy = c.getY(), cz = c.getZ();
        int x0 = cx - r, x1 = cx + r;
        int y0 = cy - ver, y1 = cy + ver;
        int z0 = cz - r, z1 = cz + r;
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
                    MetaMachine m = MetaMachine.getMachine(lv, p);
                    if (m == null || m == this || !(m instanceof IModularMachineModule<?, ?> im)) {
                        continue;
                    }
                    if (!isValidModule(m)) {
                        continue;
                    }
                    @SuppressWarnings("unchecked")
                    IModularMachineModule<MoltenModuleHostMachine, ?> mod = (IModularMachineModule<MoltenModuleHostMachine, ?>) im;
                    mod.connectToHost(this);
                    if (mod instanceof MoltenModuleMachineBase<?> base) {
                        base.onHostLinked();
                    }
                    aeWireless.onModuleChanged();
                    if (exceedsModuleLimit()) {
                        return;
                    }
                }
            }
        }
    }

    @Override
    public void scanAndConnectModules() {
        scanModules(FULL_R, FULL_VER);
    }

    /** 界面刷新调用的快速补连：只在小范围找新模块，避免每 3 秒全楼扫一次。 */
    private void quickScan() {
        scanModules(QUICK_R, QUICK_VER);
    }

    /** 模块上限：超额后不再接受新连接（避免 UI/场景过度膨胀）。 */
    @Override
    public int getMaxModuleCount() {
        return 12;
    }

    @Override
    public List<ModuleRenderInfo> getModulesForRendering() {
        try {
            return ModulePreviewSlots.moltenHostModules(getPos(), moduleRenderCache);
        } catch (Throwable t) {

            return List.of();
        }
    }

    /** {@link #getModulesForRendering()} 的有界缓存（每台宿主至多一份不可变列表）。 */
    private final ModulePreviewSlots.Cache moduleRenderCache = new ModulePreviewSlots.Cache();

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        captureCoilCells();
        scanAndConnectModules();
        aeWireless.onHostFormed();
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        safeClearModules();
        aeWireless.dropAll();
        setAeBroadcastStatus("未成形", 0);
    }

    @Override
    public void onMachineRemoved() {
        safeClearModules();
        aeWireless.dropAll();
    }

    @Override
    public void onUnload() {
        aeWireless.dropAll();
        super.onUnload();
    }

    @Override
    public void onMachinePlaced(LivingEntity player, ItemStack stack) {
        aeWireless.onPlaced(player, stack);
    }

    @Override
    public InteractionResult onUse(
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hit
    ) {
        if (player.isShiftKeyDown() && player.getItemInHand(hand).getItem() instanceof WirelessTerminalItem) {
            if (!level.isClientSide) {
                aeWireless.rebindFromPlayer(player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.onUse(state, level, pos, player, hand, hit);
    }

    /** 线圈注册路径 → 方块（惰性扫描一次；兼容 gtceu / kubejs 等不同命名空间）。 */
    private static final Map<String, Block> COIL_BLOCKS_BY_PATH = new LinkedHashMap<>();

    private static boolean coilBlocksScanned;

    private static Component coilLocalizedName(ICoilType coil) {
        if (coil == null) {
            return Component.literal("无");
        }
        return coilLocalizedName(coil.getName());
    }

    private static Component coilLocalizedName(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Component.literal("无");
        }
        int colon = raw.indexOf(':');
        String key = colon >= 0 ? raw.substring(colon + 1) : raw;
        ensureCoilBlockIndex();
        Block block = COIL_BLOCKS_BY_PATH.get(key);
        if (block == null) {
            block = COIL_BLOCKS_BY_PATH.get(key + "_coil_block");
        }
        if (block != null) {
            return block.getName();
        }
        return Component.literal(key);
    }

    private static synchronized void ensureCoilBlockIndex() {
        if (coilBlocksScanned) {
            return;
        }
        for (ResourceLocation id : ForgeRegistries.BLOCKS.getKeys()) {
            String path = id.getPath();
            if (!path.contains("coil")) {
                continue;
            }
            Block block = ForgeRegistries.BLOCKS.getValue(id);
            if (block == null) {
                continue;
            }
            COIL_BLOCKS_BY_PATH.putIfAbsent(path, block);
            if (path.endsWith("_coil_block")) {
                COIL_BLOCKS_BY_PATH.putIfAbsent(
                    path.substring(0, path.length() - "_coil_block".length()), block
                );
            }
        }
        coilBlocksScanned = true;
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
        for (int i = 0; i < textList.size(); i++) {
            Component c = textList.get(i);
            if (c.getContents() instanceof TranslatableContents tc && "gtceu.gui.machinemode".equals(tc.getKey())) {
                textList.set(
                    i,
                    Component.translatable(
                        "gtceu.gui.machinemode",
                        Component.translatable("gtlmodular.gui.molten.host")
                    )
                        .withStyle(ChatFormatting.AQUA)
                );
            }
        }
        if (isFormed() && getLevel() instanceof ServerLevel) {
            long t = getLevel().getGameTime();
            if (lastRescanTick < 0 || t - lastRescanTick >= 60) {
                lastRescanTick = t;
                quickScan();
            }
        }
        Component broadcast = aeBroadcastStatus == null || aeBroadcastStatus.isEmpty() ?
            Component.translatable("gtlmodular.gui.molten.unbound") : Component.literal(aeBroadcastStatus);
        textList.add(
            Component.translatable(
                "gtlmodular.gui.molten.broadcast",
                broadcast
                    .copy()
                    .withStyle(
                        aeBroadcastLinks > 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY
                    )
            )
        );
        if (!isFormed()) return;
        textList.add(
            Component.translatable(
                "gtlmodular.gui.molten.stored",
                FormattingUtil.formatNumbers(getTotalStoredEU()),
                FormattingUtil.formatNumbers(getTotalCapacityEU())
            )
        );
        textList.add(
            Component.translatable(
                "gtlmodular.gui.molten.module_eu",
                FormattingUtil.formatNumbers(syncedModuleDrawPerTick)
            )
        );
        Component coilName = syncedCoilName != null && !syncedCoilName.isEmpty() ? coilLocalizedName(syncedCoilName) :
            coilLocalizedName(getCoilType());
        int coilTemp = syncedCoilTemperature > 0 ? syncedCoilTemperature : getCoilTemperature();
        textList.add(
            Component.translatable(
                "gtlmodular.gui.molten.coil",
                coilName,
                FormattingUtil.formatNumbers(coilTemp)
            )
        );
        textList.add(
            Component.translatable(
                "gtlmodular.gui.molten.discount", discountPercentForTemperature(coilTemp)
            )
        );
        int blast = 0, strip = 0, ore = 0;
        for (IModularMachineModule<MoltenModuleHostMachine, ?> m : getModules()) {
            if (!m.isFormed()) {
                continue;
            }
            if (m instanceof MoltenStripperModuleMachine) {
                strip++;
            } else if (m instanceof MoltenSpaceOreModuleMachine) {
                ore++;
            } else if (m instanceof MoltenBlastModuleMachine) {
                blast++;
            }
        }
        int total = blast + strip + ore;
        textList.add(Component.translatable("gtlmodular.gui.molten.modules", total));
        if (total > 0) {
            textList.add(Component.translatable("gtlmodular.gui.molten.blast_modules", blast));
            textList.add(Component.translatable("gtlmodular.gui.molten.strip_modules", strip));
            textList.add(Component.translatable("gtlmodular.gui.molten.ore_modules", ore));
        }
    }
}
