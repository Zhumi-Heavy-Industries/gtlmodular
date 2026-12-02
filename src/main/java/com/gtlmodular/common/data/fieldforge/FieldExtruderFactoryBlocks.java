package com.gtlmodular.common.data.fieldforge;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import com.gtlmodular.common.data.CasingModels;
import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.BlockEntry;

public final class FieldExtruderFactoryBlocks {

    private FieldExtruderFactoryBlocks() {}

    public static final BlockEntry<Block> HIGH_PRESSURE_RESISTANT_CASING = casing("high_pressure_resistant_casing");

    public static final BlockEntry<Block> LITHIUM_OXIDE_CERAMIC_HEAT_RESISTANT_SHOCK_RESISTANT_MECHANICAL_CUBE = casing(
        "lithium_oxide_ceramic_heat_resistant_shock_resistant_mechanical_cube"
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
