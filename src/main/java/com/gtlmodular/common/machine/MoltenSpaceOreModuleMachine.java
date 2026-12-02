package com.gtlmodular.common.machine;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import com.gtladd.gtladditions.utils.CommonUtils;
import com.gtlmodular.common.data.module.SpaceOreModulePattern;
import com.gtlmodular.common.machine.thread.IThreadHatchPart;
import com.lowdragmc.lowdraglib.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib.syncdata.field.ManagedFieldHolder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.Comparator;
import java.util.List;

public class MoltenSpaceOreModuleMachine extends MoltenBlastModuleMachine {

    /** 自带同步字段（动力模块等级/数量/线程数）必须挂到自己的 ManagedFieldHolder 上才会同步到客户端。 */
    public static final ManagedFieldHolder MANAGED_FIELD_HOLDER = new ManagedFieldHolder(
        MoltenSpaceOreModuleMachine.class,
        MoltenModuleMachineBase.MANAGED_FIELD_HOLDER
    );

    @Override
    public ManagedFieldHolder getFieldHolder() {
        return MANAGED_FIELD_HOLDER;
    }

    public static final int GTLCORE_THREADS = 64;

    private static final String DISPLAY_PARALLEL = "9.22E";

    /** 结构里最高等级的动力模块（1 = MK1）。界面文字是客户端拼的，所以必须同步。 */
    @DescSynced
    private int syncedPowerTier = 1;

    @DescSynced
    private int syncedPowerModules;

    @DescSynced
    private int syncedThreads = GTLCORE_THREADS;

    private final List<BlockPos> powerCells = new ObjectArrayList<>();

    private int livePowerTier = -1;
    private int livePowerModules;
    private long livePowerTick = -1L;

    public MoltenSpaceOreModuleMachine(IMachineBlockEntity holder) {
        super(holder);
    }

    private void capturePowerCells() {
        powerCells.clear();
        Object o = getMultiblockState().getMatchContext().get(SpaceOreModulePattern.POWER_CELLS_KEY);
        if (o instanceof List<?> list) {
            for (Object p : list) {
                if (p instanceof BlockPos bp && !powerCells.contains(bp)) {
                    powerCells.add(bp);
                }
            }
        }
        powerCells.sort(Comparator.comparingLong(BlockPos::asLong));
        livePowerTier = -1;
        livePowerTick = -1L;
    }

    private int readPowerModuleTier(Level lv) {
        if (powerCells.isEmpty()) {
            if (!isFormed()) {
                return 1;
            }
            capturePowerCells();
            if (powerCells.isEmpty()) {
                return syncedPowerTier > 0 ? syncedPowerTier : 1;
            }
        }
        long t = lv.getGameTime();
        if (livePowerTier > 0 && livePowerTick >= 0 && t - livePowerTick < 20L) {
            return livePowerTier;
        }
        livePowerTick = t;
        int best = 0;
        int count = 0;
        for (BlockPos p : powerCells) {
            if (!lv.isLoaded(p)) {
                continue;
            }
            int tier = SpaceOreModulePattern.powerTierOf(lv.getBlockState(p));
            if (tier > 0) {
                count++;
                if (tier > best) {
                    best = tier;
                }
            }
        }
        livePowerTier = Math.max(1, best);
        livePowerModules = count;
        if (!lv.isClientSide) {
            syncedPowerTier = livePowerTier;
            syncedPowerModules = count;
            syncedThreads = threadsForTier(livePowerTier);
        }
        return livePowerTier;
    }

    public int powerModuleTier() {
        Level lv = getLevel();
        if (lv != null && !lv.isClientSide && isFormed()) {
            return readPowerModuleTier(lv);
        }
        return syncedPowerTier > 0 ? syncedPowerTier : 1;
    }

    public int powerModuleCount() {
        Level lv = getLevel();
        if (lv != null && !lv.isClientSide && isFormed()) {
            readPowerModuleTier(lv);
            return livePowerModules;
        }
        return syncedPowerModules;
    }

    public static int threadsForTier(int tier) {
        return SpaceOreModulePattern.threadsForTier(tier);
    }

    public int powerModuleThreads() {
        return threadsForTier(powerModuleTier());
    }

    /** 动力模块槽总数（结构里必须放动力模块的格子数）。 */
    public int powerCellCount() {
        return powerCells.size();
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        capturePowerCells();
        Level lv = getLevel();
        if (lv != null && !lv.isClientSide) {
            readPowerModuleTier(lv);
        }
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        powerCells.clear();
        livePowerTier = -1;
        livePowerTick = -1L;
        Level lv = getLevel();
        if (lv != null && !lv.isClientSide) {
            syncedPowerTier = 1;
            syncedPowerModules = 0;
            syncedThreads = GTLCORE_THREADS;
        }
    }

    @Override
    public void saveCustomPersistedData(CompoundTag tag, boolean forDrop) {
        super.saveCustomPersistedData(tag, forDrop);
        long[] packed = new long[powerCells.size()];
        for (int i = 0; i < packed.length; i++) {
            packed[i] = powerCells.get(i).asLong();
        }
        tag.putLongArray("GTLModularSpaceOrePowerCells", packed);
    }

    @Override
    public void loadCustomPersistedData(CompoundTag tag) {
        super.loadCustomPersistedData(tag);
        powerCells.clear();
        for (long l : tag.getLongArray("GTLModularSpaceOrePowerCells")) {
            powerCells.add(BlockPos.of(l));
        }
        powerCells.sort(Comparator.comparingLong(BlockPos::asLong));
        livePowerTier = -1;
        livePowerTick = -1L;
    }

    private int rawThreadHatchThreads() {
        for (IMultiPart part : getParts()) {
            if (part instanceof IThreadHatchPart hatch) {
                return Math.max(0, hatch.getThreads());
            }
        }
        return 0;
    }

    public int threadsFromHatchCappedByPowerModule() {
        int hatch = rawThreadHatchThreads();
        if (hatch <= 0) {
            return 0;
        }
        if (powerModuleCount() <= 0) {
            return 0;
        }
        return Math.min(hatch, powerModuleThreads());
    }

    @Override
    public int getAdditionalThread() {
        boolean hasHatch = rawThreadHatchThreads() > 0;
        int hatchThreads = hasHatch ? threadsFromHatchCappedByPowerModule() : super.getAdditionalThread();
        long bonus = (long) powerModuleThreads() - GTLCORE_THREADS + Math.max(0, hatchThreads);
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, bonus));
    }

    @Override
    public int totalThreads() {
        return (int) Math.min(
            256,
            Math.min(
                Integer.MAX_VALUE, (long) GTLCORE_THREADS + getAdditionalThread()
            )
        );
    }

    @Override
    public int engineParallelPerBatch() {
        return Integer.MAX_VALUE;
    }

    @Override
    public long parallelLimitPerBatch() {
        return Long.MAX_VALUE;
    }

    @Override
    public boolean usesGtoOverclockModel() {
        return true;
    }

    @Override
    protected boolean showsThreadLine() {
        return false;
    }

    @Override
    public int getMaxParallel() {
        return Integer.MAX_VALUE;
    }

    public static void appendConfiguredTooltips(ItemStack stack, List<Component> lines) {
        lines.add(
            Component.translatable("block.gtlmodular.molten_space_ore_module.desc")
                .withStyle(ChatFormatting.GRAY)
        );
        lines.add(
            Component.translatable(
                "gtlmodular.space.tooltip.parallel",
                Component.literal(DISPLAY_PARALLEL).withStyle(ChatFormatting.LIGHT_PURPLE)
            )
        );
        appendFluidTaxTooltip(lines);
        lines.add(
            Component.translatable(
                "gtlmodular.space.tooltip.power",
                Component.literal(String.valueOf(GTLCORE_THREADS))
                    .withStyle(ChatFormatting.GOLD),
                Component.literal(
                    String.valueOf(
                        threadsForTier(
                            SpaceOreModulePattern.MAX_POWER_TIER
                        )
                    )
                )
                    .withStyle(ChatFormatting.GOLD)
            )
                .withStyle(ChatFormatting.GRAY)
        );
    }

    @Override
    protected void addHeatCapacityLine(List<Component> textList) {}

    @Override
    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
        if (!isFormed()) {
            return;
        }
        int tier = powerModuleTier();
        int count = powerModuleCount();
        Component module = count > 0 ? Component.literal(SpaceOreModulePattern.tierName(tier) + " ×" + count)
            .withStyle(ChatFormatting.GOLD) :
            Component.translatable("gtlmodular.space.power.none")
                .withStyle(ChatFormatting.RED);
        textList.add(
            Component.translatable("gtlmodular.space.power.line", module)
                .withStyle(ChatFormatting.GRAY)
        );
        addParallelLine(textList);
        int hatchThreads = rawThreadHatchThreads();
        int shownThreads = hatchThreads > 0 ? hatchThreads : totalThreads();
        textList.add(
            Component.translatable(
                "gtladditions.multiblock.threads",
                Component.literal(String.valueOf(shownThreads))
                    .withStyle(ChatFormatting.GOLD)
            )
                .withStyle(ChatFormatting.GRAY)
        );
        if (hatchThreads > 0) {
            textList.add(
                Component.literal("线程仓: ")
                    .append(
                        Component.literal(hatchThreads + " 线程（独立线程按此数）")
                            .withStyle(ChatFormatting.GOLD)
                    )
                    .withStyle(ChatFormatting.GRAY)
            );
        }
    }

    private static void addParallelLine(List<Component> textList) {
        Component parallel = CommonUtils.INSTANCE.createLanguageRainbowComponentOnServer(
            Component.literal(DISPLAY_PARALLEL)
        );
        Component line = Component.translatable("gtceu.multiblock.parallel", parallel)
            .withStyle(ChatFormatting.GRAY);
        for (int i = 0; i < textList.size(); i++) {
            if (
                textList.get(i).getContents() instanceof TranslatableContents contents &&
                    "gtceu.multiblock.parallel".equals(contents.getKey())
            ) {
                textList.set(i, line);
                return;
            }
        }
        textList.add(line);
    }
}
