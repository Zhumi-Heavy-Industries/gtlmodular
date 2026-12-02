package com.gtlmodular.common.machine.upgrade;

import com.gregtechceu.gtceu.api.gui.fancy.TabsWidget;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;

import net.minecraft.network.chat.Component;

import com.gtladd.gtladditions.api.machine.feature.IStructureTierMachine;
import com.gtladd.gtladditions.api.machine.feature.TierCost;
import com.gtladd.gtladditions.api.machine.feature.TierRequirement;
import com.gtladd.gtladditions.api.machine.gui.StructureTierPage;
import com.gtladd.gtladditions.api.pattern.StructureTierLayout;
import com.gtladd.gtladditions.common.machine.trait.StructureTierTrait;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import kotlin.ranges.IntRange;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class StructureUpgradeSupport {

    private StructureUpgradeSupport() {}

    public static StructureTierLayout layout(
        Supplier<BlockPattern> pattern, Supplier<String[][]> slices, char tierSymbol
    ) {
        return layout(pattern, slices, ch -> ch == tierSymbol);
    }

    public static StructureTierLayout layout(
        Supplier<BlockPattern> pattern,
        Supplier<String[][]> slices,
        Predicate<Character> tierCells
    ) {
        return new StructureTierLayout(
            1,
            2,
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
            }
        );
    }

    /** 惰性物品成本：注册表在机器运行期才解析，避免注册窗口取到 null。 */
    public static TierCost cost(String id, long amount) {
        // 用官方工厂避免依赖私有构造签名，同时让新增的 tag 字段保持 null（item 成本无 tag）。
        return TierCost.Companion.of(id, amount);
    }

    public static TierRequirement requirement(TierCost... costs) {
        return new TierRequirement(Arrays.asList(costs), List.of());
    }

    public static Function1<IntRange, Unit> noOpSync() {
        return range -> Unit.INSTANCE;
    }

    public static void attachTab(TabsWidget tabs, IStructureTierMachine machine) {
        tabs.attachSubTab(new StructureTierPage(machine));
    }

    public static Component display(StructureTierTrait trait) {
        return Component.translatable(
            "gtladditions.structure_tier.display",
            trait.getStructureTier(),
            trait.getLayout().getMaxTier()
        );
    }
}
