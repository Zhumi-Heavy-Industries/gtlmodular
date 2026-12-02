package com.gtlmodular.common.data.tentacle;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import com.gtlmodular.common.block.NanochipComplexGlassBlock;
import com.gtlmodular.common.data.CasingModels;
import com.gtlmodular.common.data.GTLModularMachines;
import com.tterrag.registrate.util.entry.BlockEntry;

public final class TentacleBlocks {

    private TentacleBlocks() {}

    public static final BlockEntry<NanochipComplexGlassBlock> LASER_CASING = glass("laser_casing");

    public static final BlockEntry<Block> AMPROSIUM_ACTIVE_CASING = casing("amprosium_active_casing");

    public static final BlockEntry<NanochipComplexGlassBlock> ELECTRON_PERMEABLE_AMPROSIUM_COATED_GLASS = glass(
        "electron_permeable_amprosium_coated_glass"
    );

    public static final BlockEntry<NanochipComplexGlassBlock> AMPROSIUM_BOROSILICATE_GLASS = glass(
        "amprosium_borosilicate_glass"
    );

    public static final BlockEntry<Block> QUARK_PIPE = casing("quark_pipe");

    public static final BlockEntry<Block> BIOCOMPUTER_CASING = casing("biocomputer_casing");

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

    private static BlockEntry<NanochipComplexGlassBlock> glass(String name) {
        return GTLModularMachines.REGISTRATE
            .block(name, NanochipComplexGlassBlock::new)
            .initialProperties(() -> Blocks.GLASS)
            .properties(
                (BlockBehaviour.Properties p) -> p.strength(8.0F, 10.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn((s, l, p2, e) -> false)
                    .isRedstoneConductor((s, l, p2) -> false)
                    .isSuffocating((s, l, p2) -> false)
                    .isViewBlocking((s, l, p2) -> false)
            )
            .blockstate(CasingModels.existing(name))
            .item()
            .model(CasingModels::item)
            .build()
            .register();
    }

    public static void init() {}
}
