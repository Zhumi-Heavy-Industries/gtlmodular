package com.gtlmodular.common.machine.upgrade;

import com.gregtechceu.gtceu.api.gui.fancy.TabsWidget;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gtlmodular.common.compat.structuretier.IStructureTierMachine;
import com.gtlmodular.common.compat.structuretier.StructureTierLayout;
import com.gtlmodular.common.compat.structuretier.StructureTierTrait;
import com.gtlmodular.common.compat.structuretier.TierCost;
import com.gtlmodular.common.compat.structuretier.TierRequirement;
import kotlin.Unit;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * 结构升级的公共零件（3.3-fix15 原生实现）。
 *
 * <p>3.6 的 gtladditions 提供结构分级 + 侧栏升级页；3.3-fix15 没有这套子系统，
 * 因此分级状态机由 {@code com.gtlmodular.common.compat.structuretier} 原生实现，
 * 升级入口改放在<b>哦鲸鲸终端</b>（扫描机器后左下角弹出「结构升级」），不再挂机器侧栏页签。
 *
 * <p>两种升级方式：{@link #free()} = 直接升级（不收材料）；{@link #requirement} = 提交材料。
 */
public final class StructureUpgradeSupport {

    private StructureUpgradeSupport() {
    }

    /** 按结构切片给「第 2 级专属格」分类；其余格子归 1 级。 */
    public static StructureTierLayout layout(Supplier<BlockPattern> pattern,
                                             Supplier<String[][]> slices,
                                             char tierSymbol) {
        return layout(pattern, slices, ch -> ch == tierSymbol);
    }

    /**
     * GTO 的可选模块往往占多个符号位（例如木化工厂跨配方模块的 {@code a/b/t/d} 舱面），
     * 因此分类器按「符号是否属于模块」判定。
     */
    public static StructureTierLayout layout(Supplier<BlockPattern> pattern,
                                             Supplier<String[][]> slices,
                                             java.util.function.Predicate<Character> tierCells) {
        return new StructureTierLayout(1, 2,
                pattern::get,
                (aisle, row, column) -> {
                    String[][] data = slices.get();
                    if (aisle < 0 || aisle >= data.length || row < 0 || row >= data[aisle].length) {
                        return 1;
                    }
                    String line = data[aisle][row];
                    if (column < 0 || column >= line.length()) {
                        return 1;
                    }
                    return tierCells.test(line.charAt(column)) ? 2 : 0;
                });
    }

    /** 惰性物品成本：注册表在机器运行期才解析，避免注册窗口取到 null。 */
    public static TierCost cost(String id, long amount) {
        return TierCost.Companion.of(id, amount);
    }

    /** 提交材料升级：按清单从背包扣，付不清则部分付款。 */
    public static TierRequirement requirement(TierCost... costs) {
        return new TierRequirement(Arrays.asList(costs), List.of());
    }

    /**
     * 直接升级：不收任何材料，玩家点一下就解锁。
     *
     * <p>用于「升级所需方块玩家当时根本做不出来」的机器 —— 收材料等于卡死玩家。
     */
    public static TierRequirement free() {
        return TierRequirement.free();
    }

    /** 保留回调签名（ADD 3.6 的 tier 同步回调），3.3 下无对应 UI，行为为空。 */
    public static kotlin.jvm.functions.Function1<kotlin.ranges.IntRange, Unit> noOpSync() {
        return range -> Unit.INSTANCE;
    }

    /** 3.3 没有侧栏升级页：升级入口在哦鲸鲸终端，这里不挂任何页签。 */
    public static void attachTab(TabsWidget tabs, IStructureTierMachine machine) {
    }

    /** 结构等级提示（与 Add 自家机器的显示口径一致）。 */
    public static Component display(StructureTierTrait trait) {
        return Component.translatable("gtladditions.structure_tier.display",
                trait.getStructureTier(), trait.getLayout().getMaxTier());
    }
}
