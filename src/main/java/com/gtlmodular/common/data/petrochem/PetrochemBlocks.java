package com.gtlmodular.common.data.petrochem;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import com.gtlmodular.common.data.CasingModels;
import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.BlockEntry;

public final class PetrochemBlocks {

    private PetrochemBlocks() {}

    public static final BlockEntry<Block> SUPERCRITICAL_TURBINE_CASING = casing("supercritical_turbine_casing");

    public static final BlockEntry<Block> PIKYONIUM_MACHINE_CASING = casing("pikyonium_machine_casing");

    public static final BlockEntry<Block> CHEMICAL_GRADE_GLASS = glass("chemical_grade_glass");

    public static final BlockEntry<Block> IRIDIUM_PIPE_CASING = casing("iridium_pipe_casing");

    public static final BlockEntry<Block> PPS_CORROSION_RESISTANT_MECHANICAL_HOUSING = casing(
        "pps_corrosion_resistant_mechanical_housing"
    );

    public static final BlockEntry<Block> HIGH_STRENGTH_SUPPORT_MECHANICAL_CASING = casing(
        "high_strength_support_mechanical_casing"
    );

    public static final BlockEntry<Block> CALCIUM_OXIDE_CERAMIC_CASING = casing(
        "calcium_oxide_ceramic_anti_metal_corrosion_mechanical_block"
    );

    public static final BlockEntry<Block> INDUSTRIAL_FRAMELESS_GLASS = glass("industrial_frameless_glass");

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

    private static BlockEntry<Block> glass(String name) {
        return GTLModularMachines.REGISTRATE
            .block(name, Block::new)
            .initialProperties(() -> Blocks.GLASS)
            .properties(
                (BlockBehaviour.Properties p) -> p.strength(3.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn((s, l, pos, e) -> false)
                    .isRedstoneConductor((s, l, pos) -> false)
                    .isSuffocating((s, l, pos) -> false)
                    .isViewBlocking((s, l, pos) -> false)
            )
            .blockstate(CasingModels.existing(name))
            .item()
            .model(CasingModels::item)
            .build()
            .register();
    }

    public static void init() {}
}
