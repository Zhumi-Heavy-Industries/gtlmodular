package com.gtlmodular.common.compat.structuretier;

import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import kotlin.jvm.functions.Function3;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 3.6 的 {@code com.gtladd.gtladditions.api.pattern.StructureTierLayout} 的本地降级实现。
 *
 * <p>3.3-fix15 没有结构升级子系统。这里保留「1 级 / 2 级」两档的<b>形状</b>语义：
 * <ul>
 *   <li>{@link #getPattern()} = 完整结构（机器注册时给的那张图）；</li>
 *   <li>{@link #getBase()} = 1 级结构：把 2 级专属格替换成 {@code Predicates.any()}，
 *       ⇒ 老存档里只有 1 级结构的机器仍能成形，但永远停在 1 级；</li>
 *   <li>{@link #cells(int)} = 按打包格式（{@code aisle<<20 | row<<10 | column}）返回某档的格子，
 *       供山海终端等只读方使用。</li>
 * </ul>
 *
 * <p>完整结构的谓词数组通过反射读取（GTCEu 里是 protected 字段），不修改原对象。
 */
public final class StructureTierLayout {

    private final int minTier;
    private final int maxTier;
    private final Supplier<BlockPattern> patternSupplier;
    private final Function3<Integer, Integer, Integer, Integer> classifier;
    private BlockPattern base;

    public StructureTierLayout(int minTier, int maxTier, Supplier<BlockPattern> patternSupplier,
                               Function3<Integer, Integer, Integer, Integer> classifier) {
        this.minTier = minTier;
        this.maxTier = maxTier;
        this.patternSupplier = patternSupplier;
        this.classifier = classifier;
    }

    public int getMinTier() {
        return minTier;
    }

    public int getMaxTier() {
        return maxTier;
    }

    public BlockPattern getPattern() {
        return patternSupplier.get();
    }

    /** 1 级结构：2 级专属格全部替换成 any。 */
    public synchronized BlockPattern getBase() {
        if (base == null) {
            base = buildBase(getPattern());
        }
        return base;
    }

    /**
     * 按「已解锁到哪一档」取结构模板（上游 {@code StructureTierLayout.template} 的等价物）。
     * 3.3 只会有 1 级，因此谓词通常命中 1 → 返回 {@link #getBase()}。
     */
    public BlockPattern template(java.util.function.IntPredicate unlockedTierTest) {
        for (int tier = maxTier; tier >= minTier; tier--) {
            if (unlockedTierTest.test(tier)) {
                return tier >= 2 ? getPattern() : getBase();
            }
        }
        return getBase();
    }

    /** 某档的格子，打包格式与上游一致：{@code aisle<<20 | row<<10 | column}。 */
    public int[] cells(int tier) {
        TraceabilityPredicate[][][] shape = predicatesOf(getPattern());
        if (shape == null) {
            return new int[0];
        }
        List<Integer> out = new ArrayList<>();
        for (int aisle = 0; aisle < shape.length; aisle++) {
            for (int row = 0; row < shape[aisle].length; row++) {
                for (int column = 0; column < shape[aisle][row].length; column++) {
                    if (tierAt(aisle, row, column) == tier) {
                        out.add((aisle << 20) | (row << 10) | column);
                    }
                }
            }
        }
        int[] result = new int[out.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = out.get(i);
        }
        return result;
    }

    private int tierAt(int aisle, int row, int column) {
        Integer tier = classifier.invoke(aisle, row, column);
        return tier == null ? 0 : tier;
    }

    @SuppressWarnings("unchecked")
    private static TraceabilityPredicate[][][] predicatesOf(BlockPattern pattern) {
        try {
            Field field = BlockPattern.class.getDeclaredField("blockMatches");
            field.setAccessible(true);
            return (TraceabilityPredicate[][][]) field.get(pattern);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private BlockPattern buildBase(BlockPattern full) {
        TraceabilityPredicate[][][] predicates = predicatesOf(full);
        if (predicates == null) {
            return full;
        }
        TraceabilityPredicate[][][] copy = new TraceabilityPredicate[predicates.length][][];
        for (int aisle = 0; aisle < predicates.length; aisle++) {
            copy[aisle] = new TraceabilityPredicate[predicates[aisle].length][];
            for (int row = 0; row < predicates[aisle].length; row++) {
                copy[aisle][row] = new TraceabilityPredicate[predicates[aisle][row].length];
                for (int column = 0; column < predicates[aisle][row].length; column++) {
                    copy[aisle][row][column] = tierAt(aisle, row, column) >= 2
                            ? Predicates.any()
                            : predicates[aisle][row][column];
                }
            }
        }
        int[] centerOffset = readCenterOffset(full);
        return new BlockPattern(copy, full.structureDir, full.aisleRepetitions, centerOffset);
    }

    private static int[] readCenterOffset(BlockPattern pattern) {
        try {
            Field field = BlockPattern.class.getDeclaredField("centerOffset");
            field.setAccessible(true);
            return (int[]) field.get(pattern);
        } catch (Throwable ignored) {
            return new int[]{0, 0, 0, 0, 0};
        }
    }
}
