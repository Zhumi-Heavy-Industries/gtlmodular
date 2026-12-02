package com.gtlmodular.common.data.hpfc;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import com.gtlmodular.common.data.CasingModels;
import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.BlockEntry;

import java.util.List;

public final class HpfcBlocks {

    private HpfcBlocks() {}

    public static final BlockEntry<Block> ABS_WHITE_CASING = casing("abs_white_casing");
    public static final BlockEntry<Block> ABS_BLACK_CASING = casing("abs_black_casing");
    public static final BlockEntry<Block> ABS_BLUE_CASING = casing("abs_blue_casing");
    public static final BlockEntry<Block> ABS_BROWN_CASING = casing("abs_brown_casing");
    public static final BlockEntry<Block> ABS_CYAN_CASING = casing("abs_cyan_casing");
    public static final BlockEntry<Block> ABS_GREEN_CASING = casing("abs_green_casing");
    public static final BlockEntry<Block> ABS_GREY_CASING = casing("abs_grey_casing");
    public static final BlockEntry<Block> ABS_LIGHT_BULL_CASING = casing("abs_light_bull_casing");
    public static final BlockEntry<Block> ABS_LIGHT_GREY_CASING = casing("abs_light_grey_casing");
    public static final BlockEntry<Block> ABS_LIME_CASING = casing("abs_lime_casing");
    public static final BlockEntry<Block> ABS_MAGENTA_CASING = casing("abs_magenta_casing");
    public static final BlockEntry<Block> ABS_ORANGE_CASING = casing("abs_orange_casing");
    public static final BlockEntry<Block> ABS_PINK_CASING = casing("abs_pink_casing");
    public static final BlockEntry<Block> ABS_PURPLE_CASING = casing("abs_purple_casing");
    public static final BlockEntry<Block> ABS_RED_CASING = casing("abs_red_casing");
    public static final BlockEntry<Block> ABS_YELLOW_CASING = casing("abs_yellow_casing");

    public static final List<BlockEntry<Block>> ABS_CASINGS = List.of(
        ABS_BLACK_CASING,
        ABS_BLUE_CASING,
        ABS_BROWN_CASING,
        ABS_GREEN_CASING,
        ABS_GREY_CASING,
        ABS_LIME_CASING,
        ABS_ORANGE_CASING,
        ABS_RED_CASING,
        ABS_WHITE_CASING,
        ABS_YELLOW_CASING,
        ABS_CYAN_CASING,
        ABS_MAGENTA_CASING,
        ABS_PINK_CASING,
        ABS_PURPLE_CASING,
        ABS_LIGHT_BULL_CASING,
        ABS_LIGHT_GREY_CASING
    );

    public static final BlockEntry<Block> STRONTIUM_CARBONATE_CERAMIC_RAY_ABSORBING_CUBE = casing(
        "strontium_carbonate_ceramic_ray_absorbing_mechanical_cube"
    );

    public static final BlockEntry<Block> COBALT_OXIDE_CERAMIC_STRONG_THERMALLY_CONDUCTIVE_BLOCK = casing(
        "cobalt_oxide_ceramic_strong_thermally_conductive_mechanical_block"
    );

    private static BlockEntry<Block> casing(String name) {
        return GTLModularMachines.REGISTRATE
            .block(name, Block::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(
                (BlockBehaviour.Properties p) -> p.strength(8.0F, 10.0F).sound(SoundType.METAL)
            )
            .blockstate(CasingModels.cube(name))
            .item()
            .model(
                (context, provider) -> provider.withExistingParent(
                    context.getName(), CasingModels.location(name)
                )
            )
            .build()
            .register();
    }

    public static void init() {}
}
