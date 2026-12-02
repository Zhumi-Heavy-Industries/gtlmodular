package com.gtlmodular.common.data.coolingtower;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;
import com.lowdragmc.lowdraglib.utils.BlockInfo;

public final class CoolingTowerCondensationCenterStructures {

    public static final int WIDTH = 16;
    public static final int HEIGHT = 16;
    public static final int LENGTH = 13;

    private CoolingTowerCondensationCenterStructures() {}

    public static String[][] slices() {
        return SLICES;
    }

    private static final String[][] SLICES = {
        {
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "    5      5    ",
            "   555    555   ",
            "   555    555   ",
            "   555    555   ",
            "     555555     ",
            "   555555555    ",
            "  555555555555  ",
            "  555555555555  ",
            "  55555  55555  ",
            "   555    555   ",
            "                ",
        },
        {
            "                ",
            "                ",
            "                ",
            "                ",
            "   55      55   ",
            "   555    555   ",
            "   55      55   ",
            "    55AAAA55    ",
            "     AAAAAA     ",
            "   55AAAAAA55   ",
            "  55555555555   ",
            " 5555AAAAAA5555 ",
            " 55555AAAA55555 ",
            " 55555555555555 ",
            " 555555  555555 ",
            "  555      555  ",
        },
        {
            "     999999     ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "      AAAA      ",
            "     AAAAAA     ",
            "     AAAAAA     ",
            "    AAAAAAAA    ",
            "   5AAAAAAAA5   ",
            "  55AAAAAAAA55  ",
            "  5 AAAAAAAA 5  ",
            "  5  AAAAAA  5  ",
            "   5   55   5   ",
            "                ",
        },
        {
            " 33 9      9 33 ",
            "2 44 999999 44 2",
            "   3443  3443   ",
            " 377 37  73 773 ",
            "347 7      7 743",
            "2  73 AAAA 37  2",
            "  44 AAAAAA 44  ",
            " 22 A666666A 22 ",
            "    A666666A    ",
            "   AA666666AA   ",
            "   AA666666AA   ",
            "   AA666666AA   ",
            "    ACCCCCCA    ",
            "    ACCCCCCA    ",
            "     AAAAAA     ",
            "                ",
        },
        {
            "   9 EEEEEE 9   ",
            "    9EEEEEE9    ",
            "     999999     ",
            "     999999     ",
            "     999999     ",
            "     999999     ",
            "    A998899A    ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA666666AA   ",
            "   AACCCCCCAA   ",
            "    ACCCCCCA    ",
            "     AAAAAA     ",
            "                ",
        },
        {
            "   9 ECCCCE 9   ",
            "    9ECCCCE9    ",
            "  66 9CCCC9 66  ",
            "  6666CCCC6666  ",
            "   686CCCC686   ",
            "   8B6CCCC6B8   ",
            "    86CCCC68    ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA666666AA   ",
            "   AACCCCCCAA   ",
            "    ACCCCCCA    ",
            "     AAAAAA     ",
            "                ",
        },
        {
            "   9 ECCCCE 9   ",
            "    9ECCCCE9    ",
            "  66 9CCCC9 66  ",
            "  6666CCCC6666  ",
            "   686CCCC686   ",
            "   8B6CCCC6B8   ",
            "    86CCCC68    ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA666666AA   ",
            "   AACCCCCCAA   ",
            "    ACCCCCCA    ",
            "     AAAAAA     ",
            "                ",
        },
        {
            "   9 E6666E 9   ",
            "    9E6666E9    ",
            "     996699     ",
            "     9HHHH9     ",
            "     9HMHH9     ",
            "     8HHHH8     ",
            "    A898898A    ",
            "    A6CCCC6A    ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA6CCCC6AA   ",
            "   AA666666AA   ",
            "   AACCCCCCAA   ",
            "    ACCCCCCA    ",
            "     AAAAAA     ",
            "                ",
        },
        {
            "   99EEEEEE99   ",
            "    9EEEEEE9    ",
            "     999999     ",
            "                ",
            "                ",
            "                ",
            "    A      A    ",
            "    AF6666FA    ",
            "    A8A66A8A    ",
            "   AA8A66A8AA   ",
            "   AAGG66GGAA   ",
            "   AA666666AA   ",
            "    ACCCCCCA    ",
            "    AACCCCAA    ",
            "      AAAA      ",
            "                ",
        },
        {
            "   8 EE  EE 8   ",
            "    8EE  EE8    ",
            "     998899     ",
            "                ",
            "                ",
            "                ",
            "     A    A     ",
            "    A      A    ",
            "    A      A    ",
            "    A      A    ",
            "    AA AA AA    ",
            "    AAAAAAAA    ",
            "    AAAAAAAA    ",
            "     AAAAAA     ",
            "                ",
            "                ",
        },
        {
            "     66  66     ",
            "     668866     ",
            "     88  88     ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
        },
        {
            "     EE  EE     ",
            "     EE  EE     ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
        },
        {
            "     DD  DD     ",
            "     DD  DD     ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
            "                ",
        },
    };

    static BlockPattern build(MultiblockMachineDefinition definition) {
        FactoryBlockPattern pattern = FactoryBlockPattern.start();
        for (String[] slice : SLICES) {
            pattern.aisle(slice);
        }

        TraceabilityPredicate casing = blocksOf("gtlcore", "cold_ice_casing");

        // 不用共享 casing 谓词（.where 会 sort 拷贝，避免同一实例被两处修改）
        TraceabilityPredicate hatch = blocksOf("gtlcore", "cold_ice_casing")
            .or(
                Predicates.blocks(
                    blockOr(
                        "gtceu",
                        "frostproof_machine_casing",
                        Blocks.IRON_BLOCK
                    )
                )
            )
            .or(Predicates.autoAbilities(definition.getRecipeTypes()))
            .or(
                Predicates.abilities(PartAbility.PARALLEL_HATCH)
                    .setMaxGlobalLimited(1)
                    .setPreviewCount(1)
            )
            .or(Predicates.abilities(PartAbility.MAINTENANCE).setExactLimit(1))
            .or(Predicates.abilities(PartAbility.INPUT_LASER).setMaxGlobalLimited(1))
            .or(
                Predicates.abilities(ThreadHatchMachines.THREAD_HATCH)
                    .setMaxGlobalLimited(1)
            )
            .or(OverclockHatches.predicate())
            .or(AccelerateHatches.predicate());

        return pattern.where('C', casing)
            .where('H', hatch)
            .where('M', Predicates.controller(Predicates.blocks(definition.get())))
            .where('2', blocksOf("minecraft", "light_blue_stained_glass"))
            .where('3', blocksOf("minecraft", "blue_stained_glass"))
            .where('4', blocksOf("minecraft", "packed_ice"))
            .where('5', blocksOf("minecraft", "blue_wool"))
            .where('6', blocksOf("minecraft", "white_terracotta"))
            .where('7', blocksOf("minecraft", "blue_ice"))
            .where('8', blocksOf("minecraft", "white_concrete"))
            .where('9', blocksOf("minecraft", "blue_concrete"))
            .where('A', blocksOf("minecraft", "light_blue_concrete"))
            .where('B', blocksOf("minecraft", "light_blue_wool"))
            .where('D', blocksOf("minecraft", "brown_terracotta"))
            .where('E', blocksOf("minecraft", "white_wool"))
            .where('F', blocksOf("minecraft", "red_concrete"))
            .where('G', blocksOf("minecraft", "black_wool"))
            .where(' ', Predicates.any())
            .build();
    }

    private static TraceabilityPredicate blocksOf(String namespace, String path) {
        Block block = blockOr(namespace, path, null);
        if (block == null) {
            GTLModular.LOGGER.error(
                "[gtlmodular] 冷却塔冷凝中枢结构：方块 {}/{} 取不到（该符号退化为永不匹配）", namespace, path
            );
            ResourceLocation id = new ResourceLocation(namespace, path);
            return new TraceabilityPredicate(
                state -> {
                    Block b = ForgeRegistries.BLOCKS.getValue(id);
                    return b != null && state.getBlockState().getBlock() == b;
                },
                () -> new BlockInfo[0]
            );
        }
        return Predicates.blocks(block);
    }

    private static Block blockOr(String namespace, String path, Block fallback) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(namespace, path));
        return block == null || block == Blocks.AIR ? fallback : block;
    }
}
