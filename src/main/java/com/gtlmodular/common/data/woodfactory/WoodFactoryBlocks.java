package com.gtlmodular.common.data.woodfactory;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import com.gtlmodular.common.data.CasingModels;
import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.BlockEntry;

public final class WoodFactoryBlocks {

    private WoodFactoryBlocks() {}

    public static final BlockEntry<Block> PRESSURE_CONTAINMENT_CASING = casing("pressure_containment_casing");

    public static final BlockEntry<Block> HASTELLOY_N_75_PIPE = casing("hastelloy_n_75_pipe");

    public static final BlockEntry<Block> CHEMICAL_CORROSION_RESISTANT_PIPE_CASING = casing(
        "chemical_corrosion_resistant_pipe_casing"
    );

    public static final BlockEntry<Block> HIGH_PRESSURE_PIPE_CASING = casing("high_pressure_pipe_casing");

    public static final BlockEntry<Block> OIL_GAS_TRANSPORTATION_PIPE_CASING = casing(
        "oil_gas_transportation_pipe_casing"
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
