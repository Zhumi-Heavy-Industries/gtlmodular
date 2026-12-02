package com.gtlmodular.common.data.stellar;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import com.gtlmodular.common.data.CasingModels;
import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.BlockEntry;

public final class StellarForgeBlocks {

    private StellarForgeBlocks() {}

    public static final BlockEntry<Block> RADIATION_ABSORBENT_CASING = casing("radiation_absorbent_casing");

    public static final BlockEntry<Block> BORON_CARBIDE_CERAMIC_RADIATION_RESISTANT_MECHANICAL_CUBE = casing(
        "boron_carbide_ceramic_radiation_resistant_mechanical_cube"
    );

    public static final BlockEntry<Block> MAGNESIUM_OXIDE_CERAMIC_HIGH_TEMPERATURE_INSULATION_MECHANICAL_BLOCK = casing(
        "magnesium_oxide_ceramic_high_temperature_insulation_mechanical_block"
    );

    public static final BlockEntry<Block> MAGTECH_CASING = casing("magtech_casing");

    public static final BlockEntry<Block> PLASMA_HEATER_CASING = casing("plasma_heater_casing");

    public static final BlockEntry<Block> NEUTRONIUM_STABLE_CASING = casing("neutronium_stable_casing");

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
