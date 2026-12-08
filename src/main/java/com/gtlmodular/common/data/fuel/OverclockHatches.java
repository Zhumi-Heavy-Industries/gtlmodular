package com.gtlmodular.common.data.fuel;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.client.renderer.machine.WorkableTieredHullMachineRenderer;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.fuel.OverclockHatchPartMachine;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * ★ <b>超频仓 7 档</b>（UV ~ MAX）。
 *
 * <h2>数值</h2>
 * <p>每升一档仍使用 4 倍功率，仓只替换「耗时倍率」{@code = 1/(tier-6)}：
 * UV=50% / UHV=33.3% / UEV=25%(无损) / UIV=20% / UXV=16.7% / OpV=14.3% / MAX=12.5%。
 * 详见 {@link OverclockHatchPartMachine}。
 *
 * <h2>能力 + 范围</h2>
 * <p>7 档共用 {@link #OVERCLOCK_HATCH}；凡结构里允许放线程仓的机器都附带可插超频仓。
 *
 * @author 小爱与大肥鱼
 */
public final class OverclockHatches {

    private OverclockHatches() {
    }

    public static final PartAbility OVERCLOCK_HATCH = new PartAbility("overclock_hatch");

    /** 7 档电压（UV ~ MAX）。 */
    public static final int[] TIERS = {
            GTValues.UV, GTValues.UHV, GTValues.UEV, GTValues.UIV,
            GTValues.UXV, GTValues.OpV, GTValues.MAX
    };

    private static final String[] SUFFIXES = {"uv", "uhv", "uev", "uiv", "uxv", "opv", "max"};

    public static final List<MachineDefinition> REGISTERED = new ArrayList<>(7);

    /**
     * 结构谓词：<b>最多 1 台，可以不装</b>（不放时结构照常成型）。
     *
     * <p>上限 1 台是因为超频仓改的是整机时间倍率，装多台没有额外收益
     * （{@code OverclockHatchLogic#find} 只取第一台）；不设最小值，
     * GTCEu 的 {@code minCount} 默认 -1 ⇒ 一台不放不会被判缺件。
     */
    public static com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate predicate() {
        // ★ 0.3.643：改为惰性匹配，原因同 AccelerateHatches#predicate()。
        com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate branch = lazyBranch();
        branch.setPreviewCount(1);
        return branch;
    }

    /**
     * 兜底分支：允许放超频仓，<b>最多 1 台</b>、<b>非必需</b>、不进结构预览。
     *
     * <p>与 {@link #predicate()} 的区别是不带 {@code setPreviewCount(1)}：
     * 那个是「结构作者主动声明」时用的（预览里占一格）；
     * 本方法用于给<b>没写这一句</b>的结构兜底补位，不该在预览里多出一个位置。
     */
    public static com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate branch() {
        return lazyBranch();
    }

    /**
     * 惰性分支：匹配与预览都延迟到实际判定/绘制时才解析方块表。
     *
     * <p>原因同 {@code AccelerateHatchPredicate#lazyBranch()}：{@code Predicates.abilities(...)}
     * 在构造时就取 {@code PartAbility#getAllBlocks()} 的 memoize 快照，结构早于注册构建时
     * 会永久缓存空表，{@code PredicateBlocks} 会把它退成屏障方块 ⇒ 超频仓永远放不进。
     */
    public static com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate lazyBranch() {
        com.gregtechceu.gtceu.api.pattern.predicates.SimplePredicate simple =
                new com.gregtechceu.gtceu.api.pattern.predicates.SimplePredicate(
                        (com.gregtechceu.gtceu.api.pattern.MultiblockState state) ->
                                blocksLive().contains(state.getBlockState().getBlock()),
                        OverclockHatches::blockInfosLive);
        simple.maxCount = 1;
        com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate branch =
                new com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate();
        branch.limited.add(simple);
        return branch;
    }

    /** 实时方块表（不走 {@code getAllBlocks()} 的 memoize 缓存）。 */
    public static java.util.Set<net.minecraft.world.level.block.Block> blocksLive() {
        return java.util.Set.copyOf(OVERCLOCK_HATCH.getBlockRange(0, Integer.MAX_VALUE));
    }

    /** 结构预览用的实时候选表。 */
    public static com.lowdragmc.lowdraglib.utils.BlockInfo[] blockInfosLive() {
        return OVERCLOCK_HATCH.getBlockRange(0, Integer.MAX_VALUE).stream()
                .map(block -> com.lowdragmc.lowdraglib.utils.BlockInfo.fromBlockState(block.defaultBlockState()))
                .toArray(com.lowdragmc.lowdraglib.utils.BlockInfo[]::new);
    }

    public static void register() {
        for (int i = 0; i < TIERS.length; i++) {
            REGISTERED.add(registerOne(TIERS[i], SUFFIXES[i], i + 1));
        }
        GTLModular.LOGGER.info("[gtlmodular] 已注册超频仓 {} 档（UV~MAX，对齐 GTO 时间倍率口径）", REGISTERED.size());
    }

    private static MachineDefinition registerOne(int tier, String suffix, int mk) {
        String id = "overclock_hatch_" + suffix;
        ResourceLocation overlay = new ResourceLocation(GTLModular.MOD_ID,
                "block/machines/overclock_hatch/overclock_hatch_mk" + mk);
        double pct = OverclockHatchPartMachine.durationFactorForTier(tier) * 100.0;

        return GTLModularMachines.REGISTRATE
                .machine(id, holder -> new OverclockHatchPartMachine(holder, tier))
                .rotationState(RotationState.ALL)
                .abilities(OVERCLOCK_HATCH)
                .tier(tier)
                .renderer(() -> new WorkableTieredHullMachineRenderer(tier, overlay))
                .langValue(GTValues.VN[tier] + " Overclock Hatch")
                // 百分号直接拼进参数：语言文件里只留一个 %s，
                // 避免 %%/单独 % 在 Minecraft 的占位符解析里被判成无效格式而整体回退。
                // 不用占位符：翻译格式化实测会把 %s 原样显示。
                // 改成「前缀 + 数值 + 后缀」三段拼接，数字由代码直接算，不经过格式化器。
                .tooltips(Component.empty()
                        .append(Component.translatable("gtlmodular.overclock_hatch.tooltip.head"))
                        .append(Component.literal(fmt(pct) + "%"))
                        .append(Component.translatable("gtlmodular.overclock_hatch.tooltip.tail")))
                .register();
    }

    /** 100.0 → "100"，25.0 → "25"，33.333→"33.33"，12.5→"12.5"。 */
    private static String fmt(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v)) {
            return Long.toString((long) v);
        }
        return String.format(java.util.Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
