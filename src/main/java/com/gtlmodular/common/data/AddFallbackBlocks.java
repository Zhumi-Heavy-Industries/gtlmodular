package com.gtlmodular.common.data;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.block.NanochipComplexGlassBlock;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * GTL Additions 3.6+ 自带、但 3.3-fix15 没有的<b>结构方块</b>的自有替身。
 *
 * <p>本类只造两件真正被 {@code gtlmodular} 结构谓词引用的方块；结构判定统一走
 * {@link AddCompatBlocks}：「Add 的在就收 Add 的、不在就收这里的替身」。两个版本都能成形，
 * 老存档里放的是哪一块都认。
 *
 * <table border="1">
 *   <caption>缺件 → 本模组替身（贴图逐字节取自 GTO / ADD 3.6.2Custom，未自绘）</caption>
 *   <tr><th>ADD 方块</th><th>贴图来源</th><th>本模组 id</th></tr>
 *   <tr><td>{@code gtladditions:extreme_density_casing} 极密机械方块</td>
 *       <td>{@code gtocore:block/extreme_density_casing.png}（16×16，411 B）</td>
 *       <td>{@code gtlmodular:extreme_density_casing}</td></tr>
 *   <tr><td>{@code gtladditions:quantum_glass} 量子玻璃</td>
 *       <td>{@code gtladditions:block/casings/quantum_glass.png}（16×16，1147 B）</td>
 *       <td>{@code gtlmodular:quantum_glass}</td></tr>
 * </table>
 *
 * <p><b>为什么只这两件</b>：结构里按 {@code gtladditions:} 前缀引用的纯方块只有这两件
 * （恒星炎炀锻炉结构 {@code N}/{@code P} 位、奈亚拉托提普之触结构 {@code K}/{@code H} 位）。
 * 其余几件（{@code thread_modifier_hatch} / {@code me_super_pattern_buffer} /
 * {@code space_infinity_integrated_ore_processor}）是<b>功能性机器/仓/控制器</b>，本模组已各有
 * 自有等价物（线程仓 {@code ThreadHatchMachines.THREAD_HATCH}、样板总成
 * {@code GTLModularMachines.SUPER_PATTERN_ASSEMBLY}、天基炼矿模块
 * {@code ModuleKind.SPACE_ORE_PROCESSOR}），且 ADD 未提供可独立成块的立方贴图 —— 用普通方块
 * 顶替只会得到「能摆不能跑」的假方块，故不在此注册。
 *
 * <p><b>没有跑 runData</b>：blockstate / block model / item model / 掉落表全部手写在
 * {@code src/main/resources} 下随包发布。
 */
public final class AddFallbackBlocks {

    private AddFallbackBlocks() {
    }

    /** 极密机械方块（ADD 3.6 {@code extreme_density_casing}）—— 金属机壳。 */
    public static final BlockEntry<Block> EXTREME_DENSITY_CASING =
            casing("extreme_density_casing");

    /**
     * 量子玻璃（ADD 3.6 {@code quantum_glass}）—— 复用 {@link NanochipComplexGlassBlock}：
     * 相邻同类玻璃共享面不重复绘制，观感与复合体玻璃一致。
     */
    public static final BlockEntry<NanochipComplexGlassBlock> QUANTUM_GLASS =
            GTLModularMachines.REGISTRATE
                    .block("quantum_glass", NanochipComplexGlassBlock::new)
                    .initialProperties(() -> Blocks.GLASS)
                    .properties(p -> p.strength(3.0F)
                            .sound(SoundType.GLASS)
                            .noOcclusion()
                            .isValidSpawn((s, l, p2, e) -> false)
                            .isRedstoneConductor((s, l, p2) -> false)
                            .isSuffocating((s, l, p2) -> false)
                            .isViewBlocking((s, l, p2) -> false))
                    .item()
                    .build()
                    .register();

    /** 金属机壳：铁块底子、金属声、8/10 强度（与 {@code StellarForgeBlocks} 同口径）。 */
    private static BlockEntry<Block> casing(String name) {
        return GTLModularMachines.REGISTRATE.block(name, Block::new)
                .initialProperties(() -> Blocks.IRON_BLOCK)
                .properties((BlockBehaviour.Properties p) -> p
                        .strength(8.0F, 10.0F)
                        .sound(SoundType.METAL))
                .item()
                .build()
                .register();
    }

    /** 强制类加载（在 {@code GTLModularMachines.initBlocks()} 里、RegisterEvent&lt;Block&gt; 之前调用）。 */
    public static void init() {
        GTLModular.LOGGER.info(
                "[gtlmodular] ADD 3.3 缺件结构方块已注册 2 个："
                        + "极密机械方块 / 量子玻璃（Add 在时优先用 Add，不在时回落到这里）");
    }
}
