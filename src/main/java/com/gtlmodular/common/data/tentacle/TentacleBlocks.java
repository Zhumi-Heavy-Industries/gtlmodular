package com.gtlmodular.common.data.tentacle;

import com.gtlmodular.common.block.NanochipComplexGlassBlock;
import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 奈亚拉托提普之触（{@code gtlmodular:nyarlathoteps_tentacle}，165×48×49）结构里
 * <b>本整合包没有的方块</b>—— 只造缺的那几件，其余 26 个符号位全部落到整合包已有的方块上
 * （{@code gtlcore:} / {@code gtladditions:} / {@code gtceu:} / {@code kubejs:}，见
 * {@link NyarlathotepsTentacleStructures} 的符号表）。
 *
 * <table border="1">
 *   <caption>缺件 → 本模组新方块</caption>
 *   <tr><th>方块</th><th>外观贴图</th><th>本模组 id</th></tr>
 *   <tr><td>激光机械方块</td>
 *       <td>16×16，CTM 基底</td>
 *       <td>{@code gtlmodular:laser_casing}</td></tr>
 *   <tr><td>安普洛活性机械方块</td>
 *       <td>16×256 动画 16 帧 @frametime 1</td>
 *       <td>{@code gtlmodular:amprosium_active_casing}</td></tr>
 *   <tr><td>电子渗透安普洛涂层玻璃</td>
 *       <td>16×16</td>
 *       <td>{@code gtlmodular:electron_permeable_amprosium_coated_glass}</td></tr>
 *   <tr><td>夸克管道</td>
 *       <td>16×160 动画 10 帧 @frametime 2</td>
 *       <td>{@code gtlmodular:quark_pipe}</td></tr>
 * </table>
 *
 * <p><b>为什么这些件必须自造</b>：本模组把<b>中子素</b>命名为「安普洛」（{@code amprosium}），因此
 * {@code amprosium_active_casing} 与 {@code electron_permeable_amprosium_coated_glass}
 * 的贴图路径里写的是 {@code neutronium_*}；整合包有中子素材料，却<b>没有这几个方块</b>。
 *
 * <p>两片玻璃（{@code laser_casing} 是玻璃质感外壳）用
 * {@link NanochipComplexGlassBlock}：相邻同类玻璃共享面不重复绘制，与 NAC 的复合体玻璃同款处理。
 *
 * <p><b>没有跑 runData</b>（本工程纪律）：blockstate / block model / item model / 掉落表
 * 全部手写在 {@code src/main/resources} 下随包发布。
 */
public final class TentacleBlocks {

    private TentacleBlocks() {
    }

    /** 激光机械方块 —— 玻璃质感，结构符号 {@code C}。 */
    public static final BlockEntry<NanochipComplexGlassBlock> LASER_CASING =
            glass("laser_casing");

    /**
     * 安普洛活性机械方块（贴图 {@code neutronium_active_casing}）
     * —— 结构符号 {@code U}，16 帧动画（{@code frametime: 1}）。
     */
    public static final BlockEntry<Block> AMPROSIUM_ACTIVE_CASING =
            casing("amprosium_active_casing");

    /** 电子渗透安普洛涂层玻璃 —— 结构符号 {@code S}。 */
    public static final BlockEntry<NanochipComplexGlassBlock> ELECTRON_PERMEABLE_AMPROSIUM_COATED_GLASS =
            glass("electron_permeable_amprosium_coated_glass");

    /**
     * 安普洛强化硼玻璃（贴图 {@code neutronium_borosilicate_glass}）—— 电子渗透涂层玻璃的<b>前体</b>。
     *
     * <p>加工链：{@code 硼硅玻璃块 + 1152mB 液态中子素 →（流体固化）本方块 →
     * +288mB 硫等离子体 →（PVD）电子渗透安普洛涂层玻璃}。前体不在奈亚结构里，但它是 S 方的必经中间体。
     */
    public static final BlockEntry<NanochipComplexGlassBlock> AMPROSIUM_BOROSILICATE_GLASS =
            glass("amprosium_borosilicate_glass");

    /** 夸克管道 —— 结构符号 {@code ]}，10 帧动画（{@code frametime: 2}）。 */
    public static final BlockEntry<Block> QUARK_PIPE =
            casing("quark_pipe");

    /**
     * 生物计算机外壳（外壳有 active/inactive 两态的外观设计）—— 2026-11-01 研究链的新方块。
     *
     * <p>本模组只做<b>静态外壳</b>（不引 ActiveBlock），贴图用我方
     * {@code block/casings/biocomputer_casing.png}（16×16，不带动画，
     * 也不用 LDLib 的 CTM 连接声明）。
     *
     * <p>它是 {@code gtlmodular:nich_empty_component} 的装配线基材（{@code GTBlocks.ADVANCED_COMPUTER_CASING}
     * + 电路/细线 → 本方块）。
     */
    public static final BlockEntry<Block> BIOCOMPUTER_CASING =
            casing("biocomputer_casing");

    /** 机械方块：铁块底子、金属声、8/10 强度（与 NAC 结构方块同口径）。 */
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

    /** 玻璃类机械方块：透明、不遮挡、不阻光判定（与 {@code NanochipBlocks} 的玻璃同款属性）。 */
    private static BlockEntry<NanochipComplexGlassBlock> glass(String name) {
        return GTLModularMachines.REGISTRATE.block(name, NanochipComplexGlassBlock::new)
                .initialProperties(() -> Blocks.GLASS)
                .properties((BlockBehaviour.Properties p) -> p
                        .strength(8.0F, 10.0F)
                        .sound(SoundType.GLASS)
                        .noOcclusion()
                        .isValidSpawn((s, l, p2, e) -> false)
                        .isRedstoneConductor((s, l, p2) -> false)
                        .isSuffocating((s, l, p2) -> false)
                        .isViewBlocking((s, l, p2) -> false))
                .item()
                .build()
                .register();
    }

    /** 强制类加载（在机器注册链里调一次）。 */
    public static void init() {
        com.gtlmodular.GTLModular.LOGGER.info(
                "[gtlmodular] 奈亚拉托提普之触·结构缺件方块已注册 5 个："
                        + "激光机械方块 / 安普洛活性机械方块 / 电子渗透安普洛涂层玻璃 / 夸克管道"
                        + " / 生物计算机外壳（研究链 0.3.270 新增）");
    }
}
