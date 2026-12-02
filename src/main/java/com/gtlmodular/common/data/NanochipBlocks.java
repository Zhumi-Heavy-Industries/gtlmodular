package com.gtlmodular.common.data;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.block.NanochipComplexGlassBlock;
import com.tterrag.registrate.Registrate;
import com.tterrag.registrate.builders.BlockBuilder;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.nullness.NonNullFunction;

public final class NanochipBlocks {

    private NanochipBlocks() {}

    public static final BlockEntry<Block> MESH_INTERFACE_CASING = cube("nanochip_mesh_interface_casing", 6.0F, 8.0F);

    public static final BlockEntry<Block> REINFORCEMENT_CASING = cube("nanochip_reinforcement_casing", 8.0F, 10.0F);

    public static final BlockEntry<Block> COMPUTATIONAL_MATRIX_CASING = cube(
        "nanochip_computational_matrix_casing", 8.0F, 10.0F
    );

    public static final BlockEntry<Block> FIREWALL_PROJECTION_CASING = REGISTRATE_BLOCK(
        "nanochip_firewall_projection_casing"
    )
        .properties(p -> p.strength(8.0F, 10.0F))
        .blockstate(CasingModels.existing("nanochip_firewall_projection_casing"))
        .item()
        .model(CasingModels::item)
        .build()
        .register();

    public static final BlockEntry<Block> UHV_SOLENOID_SUPERCONDUCTOR_COIL = REGISTRATE_BLOCK(
        "uhv_solenoid_superconductor_coil", 8.0F, 10.0F
    );

    public static final BlockEntry<Block> UEV_SOLENOID_SUPERCONDUCTOR_COIL = REGISTRATE_BLOCK(
        "uev_solenoid_superconductor_coil", 8.0F, 10.0F
    );

    public static final BlockEntry<Block> NAQUADRIA_REINFORCED_WATER_PLANT_CASING = REGISTRATE_BLOCK(
        "naquadria_reinforced_water_plant_casing", 8.0F, 10.0F
    );

    public static final BlockEntry<Block> SHIELDED_ACCELERATOR_CASING = REGISTRATE_BLOCK(
        "shielded_accelerator_casing", 8.0F, 10.0F
    );

    public static final BlockEntry<NanochipComplexGlassBlock> NON_PHOTONIC_MATTER_EXCLUSION_GLASS = REGISTRATE_BLOCK(
        "non_photonic_matter_exclusion_glass", NanochipComplexGlassBlock::new
    )
        .initialProperties(() -> Blocks.GLASS)
        .properties(
            p -> p.strength(3.0F)
                .sound(SoundType.GLASS)
                .noOcclusion()
                .isValidSpawn((s, l, p2, e) -> false)
                .isRedstoneConductor((s, l, p2) -> false)
                .isSuffocating((s, l, p2) -> false)
                .isViewBlocking((s, l, p2) -> false)
        )
        .blockstate(CasingModels.existing("non_photonic_matter_exclusion_glass"))
        .item()
        .model(CasingModels::item)
        .build()
        .register();

    public static final BlockEntry<Block> NAQUADAH_ALLOY_SHEETMETAL = REGISTRATE_BLOCK(
        "naquadah_alloy_sheetmetal", 6.0F, 8.0F
    );

    public static final BlockEntry<Block> SUPERCONDUCTOR_UEV_BASE_SHEETMETAL = REGISTRATE_BLOCK(
        "superconductor_uev_base_sheetmetal", 6.0F, 8.0F
    );

    private static BlockBuilder<Block, Registrate> REGISTRATE_BLOCK(String name) {
        return GTLModularMachines.REGISTRATE.block(name, Block::new);
    }

    private static BlockEntry<Block> REGISTRATE_BLOCK(
        String name, float destroyTime, float explosionResistance
    ) {
        return REGISTRATE_BLOCK(name)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(
                (BlockBehaviour.Properties p) -> p.strength(destroyTime, explosionResistance)
            )
            .blockstate(CasingModels.existing(name))
            .item()
            .model(CasingModels::item)
            .build()
            .register();
    }

    private static <T extends Block> BlockBuilder<T, Registrate> REGISTRATE_BLOCK(
        String name, NonNullFunction<BlockBehaviour.Properties, T> factory
    ) {
        return GTLModularMachines.REGISTRATE.block(name, factory);
    }

    private static BlockEntry<Block> cube(
        String name, float destroyTime, float explosionResistance
    ) {
        return REGISTRATE_BLOCK(name)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(
                (BlockBehaviour.Properties p) -> p.strength(destroyTime, explosionResistance)
            )
            .blockstate(CasingModels.cube(name))
            .item()
            .model(CasingModels::item)
            .build()
            .register();
    }

    private static ResourceLocation modLoc(String path) {
        return new ResourceLocation(GTLModular.MOD_ID, path);
    }

    public static void init() {}
}
