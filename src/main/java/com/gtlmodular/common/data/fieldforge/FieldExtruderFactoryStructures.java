package com.gtlmodular.common.data.fieldforge;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.api.pattern.predicates.SimplePredicate;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;
import com.lowdragmc.lowdraglib.utils.BlockInfo;

public final class FieldExtruderFactoryStructures {

    static final int WIDTH = 29;
    static final int HEIGHT = 15;
    static final int LENGTH = 15;

    private FieldExtruderFactoryStructures() {}

    public static String[][] slices() {
        return SLICES;
    }

    private static final String[][] SLICES = {
        {
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   DDDDD   LDLDL    ",
            "    DBCBD   D   D   DBCBD    ",
            "    DBCBD   D   D   DBCBD    ",
            "    DBCBD   D   D   DBCBD    ",
            "    LDLDL   DDDDD   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
        },
        {
            "    LDLDL   LDLDL   LDLDL    ",
            "    DD DD   DD DD   DD DD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "AAAAADDDAAAAADDDAAAAADDDAAAAA",
            "AFFFADDDAFFFADDDAFFFADDDAFFFA",
            "E   EDDDE   EDDDE   EDDDE   E",
            "    DDDDD   DDDDD   DDDDD    ",
            "E   EDDDE   EDDDE   EDDDE   E",
            "AFFFADDDAFFFADDDAFFFADDDAFFFA",
            "AAAAADDDAAAAADDDAAAAADDDAAAAA",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DD DD   DD DD   DD DD    ",
            "    LDLDL   LDLDL   LDLDL    ",
        },
        {
            "    LDLDL   LDLDL   LDLDL    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AFFFAFFFAFFFAFFFAFFFAFFFAFFFA",
            "EEEEE   EEEEE   EEEEE   EEEEE",
            "                             ",
            "EEEEE   EEEEE   EEEEE   EEEEE",
            "AFFFAFFFAFFFAFFFAFFFAFFFAFFFA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "    LDLDL   LDLDL   LDLDL    ",
        },
        {
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AIIIA   AIIIA   AIIIA   AIIIA",
            "A   A   A   A   A   AFFFA   A",
            "F   F   F   F   F   F   F   F",
            "                             ",
            "F   F   F   F   F   F   F   F",
            "A   AFFFA   A   A   A   A   A",
            "AIIIA   AIIIA   AIIIA   AIIIA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
        },
        {
            "    DDDDD   DDDDD   DDDDD    ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "BAAAD   DAAAD   DAAAD   DAAAB",
            "C   C   C   C   C   C   C   C",
            "BJJJD   DJJJD   DJJJD   DJJJB",
            "A   A   A   A   A   A   A   A",
            "F   F   F   F   F   F   F   F",
            "                             ",
            "F   F   F   F   F   F   F   F",
            "A   A   A   A   A   A   A   A",
            "BJJJD   DJJJD   DJJJD   DJJJB",
            "C   C   C   C   C   C   C   C",
            "BAAAD   DAAAD   DAAAD   DAAAB",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "    DDDDD   DDDDD   DDDDD    ",
        },
        {
            "                             ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "B   D   D   D   D   D   D   B",
            "CGGGC   CGGGC   CGGGC   CGGGC",
            "BJJJD   DJJJD   DJJJD   DJJJB",
            "A   A   A   A   A   A   A   A",
            "F   F   F   F   F   F   F   F",
            "                             ",
            "F   F   F   F   F   F   F   F",
            "A   A   A   A   A   A   A   A",
            "BJJJD   DJJJD   DJJJD   DJJJB",
            "CGGGC   CGGGC   CGGGC   CGGGC",
            "B   D   D   D   D   D   D   B",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "                             ",
        },
        {
            "                             ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "B   D   D   D   D   D   D   B",
            "DHHHHHHHHHHHHHHHHHHHHHHHHHHHD",
            "BKKKD   DKKKD   DKKKD   DKKKB",
            "A   A   A   A   A   A   A   A",
            "F   F   F   F   F   F   F   F",
            "                             ",
            "F   F   F   F   F   F   F   F",
            "A   A   A   A   A   A   A   A",
            "BKKKD   DKKKD   DKKKD   DKKKB",
            "DHHHHHHHHHHHHHHHHHHHHHHHHHHHD",
            "B   D   D   D   D   D   D   B",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "                             ",
        },
        {
            "                             ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "B   D   D   D   D   D   D   B",
            "DIIIIIIIIIIIIIIIIIIIIIIIIIIID",
            "BKKKD   DKKKD   DKKKD   DKKKB",
            "A   A   A   A   A   A   A   A",
            "F   F   F   F   F   F   F   F",
            "                             ",
            "F   F   F   F   F   F   F   F",
            "A   A   A   A   A   A   A   A",
            "BKKKD   DKKKD   DKKKD   DKKKB",
            "DIIIIIIIIIIIIIIIIIIIIIIIIIIID",
            "B   D   D   D   D   D   D   B",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "                             ",
        },
        {
            "                             ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "B   D   D   D   D   D   D   B",
            "DHHHHHHHHHHHHHHHHHHHHHHHHHHHD",
            "BKKKD   DKKKD   DKKKD   DKKKB",
            "A   A   A   A   A   A   A   A",
            "F   F   F   F   F   F   F   F",
            "                             ",
            "F   F   F   F   F   F   F   F",
            "A   A   A   A   A   A   A   A",
            "BKKKD   DKKKD   DKKKD   DKKKB",
            "DHHHHHHHHHHHHHHHHHHHHHHHHHHHD",
            "B   D   D   D   D   D   D   B",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "                             ",
        },
        {
            "                             ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "B   D   D   D   D   D   D   B",
            "CGGGC   CGGGC   CGGGC   CGGGC",
            "BJJJD   DJJJD   DJJJD   DJJJB",
            "A   A   A   A   A   A   A   A",
            "F   F   F   F   F   F   F   F",
            "                             ",
            "F   F   F   F   F   F   F   F",
            "A   A   A   A   A   A   A   A",
            "BJJJD   DJJJD   DJJJD   DJJJB",
            "CGGGC   CGGGC   CGGGC   CGGGC",
            "B   D   D   D   D   D   D   B",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "                             ",
        },
        {
            "    DDDDD   DDDDD   DDDDD    ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "BAAAD   DAAAD   DAAAD   DAAAB",
            "C   C   C   C   C   C   C   C",
            "BJJJD   DJJJD   DJJJD   DJJJB",
            "A   A   A   A   A   A   A   A",
            "F   F   F   F   F   F   F   F",
            "                             ",
            "F   F   F   F   F   F   F   F",
            "A   A   A   A   A   A   A   A",
            "BJJJD   DJJJD   DJJJD   DJJJB",
            "C   C   C   C   C   C   C   C",
            "BAAAD   DAAAD   DAAAD   DAAAB",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "    DDDDD   DDDDD   DDDDD    ",
        },
        {
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AIIIA   AIIIA   AIIIA   AIIIA",
            "A   AFFFA   A   A   A   A   A",
            "F   F   F   F   F   F   F   F",
            "                             ",
            "F   F   F   F   F   F   F   F",
            "A   A   A   A   A   AFFFA   A",
            "AIIIA   AIIIA   AIIIA   AIIIA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
        },
        {
            "    LDLDL   LDLDL   LDLDL    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AFFFAFFFAFFFAFFFAFFFAFFFAFFFA",
            "EEEEE   EEEEE   EEEEE   EEEEE",
            "                             ",
            "EEEEE   EEEEE   EEEEE   EEEEE",
            "AFFFAFFFAFFFAFFFAFFFAFFFAFFFA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "AAAAA   AAAAA   AAAAA   AAAAA",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "    LDLDL   LDLDL   LDLDL    ",
        },
        {
            "    LDLDL   LDLDL   LDLDL    ",
            "    DD DD   DD DD   DD DD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "AAAAADDDAAAAADDDAAAAADDDAAAAA",
            "AFFFADDDAFFFADDDAFFFADDDAFFFA",
            "E   EDDDE   EDDDE   EDDDE   E",
            "    DDDDD   DDDDD   DDDDD    ",
            "E   EDDDE   EDDDE   EDDDE   E",
            "AFFFADDDAFFFADDDAFFFADDDAFFFA",
            "AAAAADDDAAAAADDDAAAAADDDAAAAA",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DDDDD   DDDDD   DDDDD    ",
            "    DD DD   DD DD   DD DD    ",
            "    LDLDL   LDLDL   LDLDL    ",
        },
        {
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   DDDDD   LDLDL    ",
            "    DBCBD   DBBBD   DBCBD    ",
            "    DBCBD   DBaBD   DBCBD    ",
            "    DBCBD   DBBBD   DBCBD    ",
            "    LDLDL   DDDDD   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
            "    LDLDL   LDLDL   LDLDL    ",
        },
    };

    public static BlockPattern build(MultiblockMachineDefinition definition) {
        // 否则 GTCEu 会在 FactoryBlockPattern.build() 里抛
        verifySymbols();

        TraceabilityPredicate hatchCasing = blocksOf("gtceu", "high_power_casing")
            .or(ability(PartAbility.IMPORT_ITEMS).setPreviewCount(1))
            .or(ability(PartAbility.EXPORT_ITEMS).setPreviewCount(1))
            .or(ability(PartAbility.IMPORT_FLUIDS).setPreviewCount(1))
            .or(ability(PartAbility.EXPORT_FLUIDS).setPreviewCount(1))
            .or(ability(PartAbility.INPUT_ENERGY).setMaxGlobalLimited(8, 0))
            .or(ability(PartAbility.INPUT_LASER).setMaxGlobalLimited(4, 1))
            .or(ability(ThreadHatchMachines.THREAD_HATCH).setMaxGlobalLimited(1))
            .or(OverclockHatches.predicate())
            .or(AccelerateHatches.predicate())
            .or(
                ability(PartAbility.PARALLEL_HATCH)
                    .setMaxGlobalLimited(1)
                    .setPreviewCount(1)
            )
            .or(ability(PartAbility.MAINTENANCE).setExactLimit(1));

        return FactoryBlockPattern.start()
            .aisle(SLICES[0])
            .aisle(SLICES[1])
            .aisle(SLICES[2])
            .aisle(SLICES[3])
            .aisle(SLICES[4])
            .aisle(SLICES[5])
            .aisle(SLICES[6])
            .aisle(SLICES[7])
            .aisle(SLICES[8])
            .aisle(SLICES[9])
            .aisle(SLICES[10])
            .aisle(SLICES[11])
            .aisle(SLICES[12])
            .aisle(SLICES[13])
            .aisle(SLICES[14])
            .where('a', Predicates.controller(Predicates.blocks(definition.get())))
            .where(
                'A',
                Predicates.blocks(
                    FieldExtruderFactoryBlocks.HIGH_PRESSURE_RESISTANT_CASING.get()
                )
            )
            .where('B', hatchCasing)
            .where('C', blocksOf("kubejs", "containment_field_generator"))
            .where('D', blocksOf("gtlcore", "molecular_casing"))
            .where(
                'E',
                Predicates.blocks(
                    FieldExtruderFactoryBlocks.LITHIUM_OXIDE_CERAMIC_HEAT_RESISTANT_SHOCK_RESISTANT_MECHANICAL_CUBE
                        .get()
                )
            )
            .where('F', blocksOf("gtceu", "borosilicate_glass_block"))
            .where('G', blocksOf("gtlcore", "hyper_core"))
            .where('H', blocksOf("kubejs", "accelerated_pipeline"))
            .where('I', blocksOf("gtceu", "electrolytic_cell"))
            .where('J', blocksOf("gtceu", "fusion_glass"))
            .where('K', blocksOf("gtlcore", "hyper_mechanical_casing"))
            .where('L', blocksOf("gtceu", "tritanium_frame"))
            .where(' ', Predicates.any())
            .build();
    }

    private static final String DECLARED_SYMBOLS = "aABCDEFGHIJKL ";

    private static void verifySymbols() {
        for (int z = 0; z < SLICES.length; z++) {
            String[] rows = SLICES[z];
            for (int y = 0; y < rows.length; y++) {
                String row = rows[y];
                for (int x = 0; x < row.length(); x++) {
                    char c = row.charAt(x);
                    if (DECLARED_SYMBOLS.indexOf(c) < 0) {
                        throw new IllegalStateException(
                            String.format(
                                "力场压模零件工厂结构：符号 '%c'（0x%02X）在 SLICES[%d][%d] 第 %d 列出现，" + "但没有对应的 .where(...) 绑定。" +
                                    "DECLARED_SYMBOLS=%s。" + "请在该类里补 where 并把它加进 DECLARED_SYMBOLS。",
                                c, (int) c, z, y, x, DECLARED_SYMBOLS
                            )
                        );
                    }
                }
            }
        }
        if (SLICES.length != LENGTH) {
            throw new IllegalStateException(
                String.format("力场压模零件工厂结构：SLICES 有 %d 片，但 LENGTH=%d", SLICES.length, LENGTH)
            );
        }
        for (String[] rows : SLICES) {
            if (rows.length != HEIGHT) {
                throw new IllegalStateException(
                    String.format("力场压模零件工厂结构：某片有 %d 行，但 HEIGHT=%d", rows.length, HEIGHT)
                );
            }
            for (String row : rows) {
                if (row.length() != WIDTH) {
                    throw new IllegalStateException(
                        String.format("力场压模零件工厂结构：某行宽 %d，但 WIDTH=%d", row.length(), WIDTH)
                    );
                }
            }
        }
    }

    private static TraceabilityPredicate blocksOf(String namespace, String path) {
        Block block = blockById(new ResourceLocation(namespace, path));
        if (block == null) {
            throw new IllegalStateException(
                String.format(
                    "力场压模零件工厂结构：方块 %s:%s 在注册表里取不到。" + "该符号对应的格子将永远判不中、机器无法成形。" + "请核对方块 id（注意 GTCEu 有些方块带 _block 后缀，" +
                        "如 borosilicate_glass_block）。",
                    namespace, path
                )
            );
        }
        TraceabilityPredicate predicate = Predicates.blocks(block);
        BlockInfo[] candidates = { BlockInfo.fromBlockState(block.defaultBlockState()) };
        for (SimplePredicate simple : predicate.common) {
            simple.candidates = () -> candidates;
        }
        return predicate;
    }

    private static TraceabilityPredicate ability(PartAbility ability) {
        if (ability.getAllBlocks().isEmpty()) {
            GTLModular.LOGGER.error(
                "[gtlmodular] 力场压模零件工厂结构：PartAbility[{}] 下没有任何方块（该能力退化为永不匹配）",
                ability.getName()
            );
            return new TraceabilityPredicate(state -> false, () -> new BlockInfo[0]);
        }
        TraceabilityPredicate predicate = Predicates.abilities(ability);
        Block representative = representative(ability);
        if (representative != null) {
            BlockInfo[] candidates = { BlockInfo.fromBlockState(representative.defaultBlockState()) };
            for (SimplePredicate simple : predicate.common) {
                simple.candidates = () -> candidates;
            }
            for (SimplePredicate simple : predicate.limited) {
                simple.candidates = () -> candidates;
            }
        }
        return predicate;
    }

    private static Block representative(PartAbility ability) {
        Block best = null;
        String bestId = null;
        for (Block block : ability.getAllBlocks()) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (id == null) continue;
            String key = id.toString();
            if (bestId == null || key.compareTo(bestId) < 0) {
                best = block;
                bestId = key;
            }
        }
        return best;
    }

    private static Block blockById(ResourceLocation id) {
        Block block = ForgeRegistries.BLOCKS.getValue(id);
        return (block == null || block == Blocks.AIR) ? null : block;
    }
}
