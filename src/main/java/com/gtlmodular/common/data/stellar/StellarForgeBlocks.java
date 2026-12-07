package com.gtlmodular.common.data.stellar;

import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 恒星炎炀锻炉结构里
 * <b>本整合包没有的 6 种机壳方块</b>—— 只造缺的那几件，其余符号位全部落到整合包已有的方块上。
 *
 * <table border="1">
 *   <caption>缺件 → 本模组新方块</caption>
 *   <tr><th>方块</th><th>贴图</th><th>本模组 id</th></tr>
 *   <tr><td>辐射吸收机械方块</td>
 *       <td>{@code block/radiation_absorbent_casing.png}（16×16）</td>
 *       <td>{@code gtlmodular:radiation_absorbent_casing}</td></tr>
 *   <tr><td>碳化硼陶瓷耐辐射机械方块</td>
 *       <td>{@code block/boron_carbide_ceramic_radiation_resistant_mechanical_cube.png}（16×16）</td>
 *       <td>{@code gtlmodular:boron_carbide_ceramic_radiation_resistant_mechanical_cube}</td></tr>
 *   <tr><td>氧化镁陶瓷高温绝缘机械方块</td>
 *       <td>{@code block/magnesium_oxide_ceramic_high_temperature_insulation_mechanical_block.png}（16×16）</td>
 *       <td>{@code gtlmodular:magnesium_oxide_ceramic_high_temperature_insulation_mechanical_block}</td></tr>
 *   <tr><td>磁力机械方块</td>
 *       <td>{@code block/casings/magtech_casing.png}（16×16）</td>
 *       <td>{@code gtlmodular:magtech_casing}</td></tr>
 *   <tr><td>等离子加热机械方块</td>
 *       <td>{@code block/plasma_heater_casing.png}（16×48 动画 3 帧）</td>
 *       <td>{@code gtlmodular:plasma_heater_casing}</td></tr>
 *   <tr><td>中子稳定机械方块</td>
 *       <td>{@code block/neutronium_stable_casing.png}（16×16）</td>
 *       <td>{@code gtlmodular:neutronium_stable_casing}</td></tr>
 * </table>
 *
 * <p><b>为什么这 6 件必须自造</b>：整合包里没有这 6 个方块，而结构把这些机壳符号位
 * 绑在它们身上；整合包只有 {@code gtlcore} / {@code gtladditions}，
 * 因此按「只补缺件」的口径在本模组重建。
 *
 * <p>贴图：{@code magtech_casing} 放在 {@code block/casings/} 下，其余 5 件在
 * {@code block/} 根下。5 件静态贴图不带 {@code .mcmeta}；只有 {@code plasma_heater_casing}
 * 的 mcmeta 带 {@code animation}，随包保留（只保留 {@code animation} 段）。
 *
 * <p><b>没有跑 runData</b>（本工程纪律）：blockstate / block model / item model / 掉落表
 * 全部手写在 {@code src/main/resources} 下随包发布。
 */
public final class StellarForgeBlocks {

    private StellarForgeBlocks() {
    }

    /** 辐射吸收机械方块。 */
    public static final BlockEntry<Block> RADIATION_ABSORBENT_CASING =
            casing("radiation_absorbent_casing");

    /** 碳化硼陶瓷耐辐射机械方块。 */
    public static final BlockEntry<Block> BORON_CARBIDE_CERAMIC_RADIATION_RESISTANT_MECHANICAL_CUBE =
            casing("boron_carbide_ceramic_radiation_resistant_mechanical_cube");

    /** 氧化镁陶瓷高温绝缘机械方块。 */
    public static final BlockEntry<Block> MAGNESIUM_OXIDE_CERAMIC_HIGH_TEMPERATURE_INSULATION_MECHANICAL_BLOCK =
            casing("magnesium_oxide_ceramic_high_temperature_insulation_mechanical_block");

    /** 磁力机械方块（贴图在 {@code block/casings/} 子目录）。 */
    public static final BlockEntry<Block> MAGTECH_CASING =
            casing("magtech_casing");

    /**
     * 等离子加热机械方块
     * —— 贴图 16×48，3 帧动画（{@code frametime: 20}，{@code interpolate: true}），
     * 随包附带 {@code plasma_heater_casing.png.mcmeta}。
     */
    public static final BlockEntry<Block> PLASMA_HEATER_CASING =
            casing("plasma_heater_casing");

    /** 中子稳定机械方块。 */
    public static final BlockEntry<Block> NEUTRONIUM_STABLE_CASING =
            casing("neutronium_stable_casing");

    /** 机械方块：铁块底子、金属声、8/10 强度（与 {@link com.gtlmodular.common.data.tentacle.TentacleBlocks} 同口径）。 */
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

    /** 强制类加载（在机器注册链里调一次）。 */
    public static void init() {
        com.gtlmodular.GTLModular.LOGGER.info(
                "[gtlmodular] 恒星炎炀锻炉·结构缺件方块已注册 6 个："
                        + "辐射吸收机械方块 / 碳化硼陶瓷耐辐射机械方块 / 氧化镁陶瓷高温绝缘机械方块 / "
                        + "磁力机械方块 / 等离子加热机械方块 / 中子稳定机械方块");
    }
}
