package com.gtlmodular.common.data.component;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.common.data.GCyMBlocks;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;

import java.util.ArrayList;
import java.util.List;

final class ComponentAssemblerStructures {

    private static final String[] CAL_TIERS = {
        "lv", "mv", "hv", "ev", "iv", "luv", "zpm", "uv", "uhv", "uev", "uiv", "uxv", "opv", "max"
    };

    private ComponentAssemblerStructures() {}

    static BlockPattern buildFull(MultiblockMachineDefinition definition) {
        return build(definition, FULL_SLICES);
    }

    public static String[][] fullSlices() {
        return FULL_SLICES;
    }

    private static final String TIER1_CHARS = "AaCD EFGHIJS";

    public static boolean isTier2Cell(char ch) {
        return TIER1_CHARS.indexOf(ch) < 0;
    }

    private static BlockPattern build(MultiblockMachineDefinition definition, String[][] slices) {
        FactoryBlockPattern pattern = FactoryBlockPattern.start();
        for (String[] slice : slices) {
            pattern.aisle(slice);
        }

        TraceabilityPredicate io = Predicates.autoAbilities(definition.getRecipeTypes());
        TraceabilityPredicate extra = Predicates.abilities(PartAbility.MAINTENANCE)
            .setExactLimit(1)
            .or(Predicates.abilities(PartAbility.PARALLEL_HATCH).setMaxGlobalLimited(1))
            .or(
                Predicates.abilities(ThreadHatchMachines.THREAD_HATCH)
                    .setMaxGlobalLimited(1)
            )
            .or(OverclockHatches.predicate())
            .or(AccelerateHatches.predicate());
        TraceabilityPredicate hatchable = Predicates.blocks(GTBlocks.CASING_STEEL_SOLID.get()).or(io).or(extra);
        TraceabilityPredicate steel = Predicates.blocks(GTBlocks.CASING_STEEL_SOLID.get());

        TraceabilityPredicate ioNoLimit = Predicates.abilities(PartAbility.INPUT_ENERGY)
            .or(Predicates.abilities(PartAbility.OUTPUT_ENERGY))
            .or(Predicates.abilities(PartAbility.IMPORT_ITEMS))
            .or(Predicates.abilities(PartAbility.EXPORT_ITEMS))
            .or(Predicates.abilities(PartAbility.IMPORT_FLUIDS))
            .or(Predicates.abilities(PartAbility.EXPORT_FLUIDS));
        TraceabilityPredicate extraNoLimit = Predicates.abilities(PartAbility.MAINTENANCE)
            .or(Predicates.abilities(PartAbility.PARALLEL_HATCH))
            .or(Predicates.abilities(ThreadHatchMachines.THREAD_HATCH))
            .or(Predicates.abilities(OverclockHatches.OVERCLOCK_HATCH))
            .or(Predicates.abilities(AccelerateHatches.ACCELERATE_HATCH));
        TraceabilityPredicate hatchableNoLimit = Predicates.blocks(GTBlocks.CASING_STEEL_SOLID.get()).or(ioNoLimit)
            .or(extraNoLimit);
        TraceabilityPredicate laserSafeNoLimit = Predicates.blocks(GCyMBlocks.CASING_LASER_SAFE_ENGRAVING.get())
            .or(Predicates.abilities(PartAbility.INPUT_LASER));

        TraceabilityPredicate calCasings = calCasings();
        Block multiFunctional = block("gtlcore:multi_functional_casing", GTBlocks.CASING_STEEL_SOLID.get());
        Block processCasing = block("gtlcore:process_machine_casing", GTBlocks.CASING_STEEL_SOLID.get());
        Block oxidation = block(
            "gtlcore:oxidation_resistant_hastelloy_n_mechanical_casing",
            GTBlocks.CASING_STEEL_SOLID.get()
        );

        return pattern.where('S', Predicates.controller(Predicates.blocks(definition.get())))
            .where('A', steel)
            .where('a', hatchable)
            .where('C', Predicates.blocks(GTBlocks.CASING_GRATE.get()))
            .where('D', Predicates.blocks(GTBlocks.CASING_TEMPERED_GLASS.get()))
            .where('E', Predicates.blocks(GTBlocks.STEEL_HULL.get()))
            .where('F', calCasings)
            .where('G', Predicates.blocks(multiFunctional))
            .where(
                'H',
                Predicates.blocks(
                    ChemicalHelper.getBlock(TagPrefix.frameGt, GTMaterials.Steel)
                )
            )
            .where('I', Predicates.blocks(Blocks.IRON_BARS))
            .where('J', Predicates.blocks(GTBlocks.CASING_STEEL_GEARBOX.get()))
            .where('b', calCasings)
            .where('c', Predicates.blocks(GCyMBlocks.CASING_NONCONDUCTING.get()))
            .where('d', steel)
            .where('e', Predicates.blocks(GTBlocks.CASING_ASSEMBLY_CONTROL.get()))
            .where('f', Predicates.blocks(GTBlocks.STEEL_HULL.get()))
            .where('g', Predicates.blocks(GTBlocks.CASING_ASSEMBLY_LINE.get()))
            .where('h', Predicates.blocks(GTBlocks.CASING_GRATE.get()))
            .where(
                'i',
                Predicates.blocks(
                    ChemicalHelper.getBlock(TagPrefix.frameGt, GTMaterials.Trinium)
                )
            )
            .where('j', Predicates.blocks(processCasing))
            .where('k', Predicates.blocks(oxidation))
            .where('m', Predicates.blocks(GTBlocks.CASING_LAMINATED_GLASS.get()))
            .where('n', Predicates.blocks(GTBlocks.CASING_TEMPERED_GLASS.get()))
            .where('o', Predicates.blocks(GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE.get()))
            .where('p', Predicates.blocks(Blocks.IRON_BARS))
            .where('Q', hatchableNoLimit)
            .where('L', laserSafeNoLimit)
            .build();
    }

    private static TraceabilityPredicate calCasings() {
        List<Block> list = new ArrayList<>(CAL_TIERS.length);
        for (int i = 0; i < CAL_TIERS.length; i++) {
            Block block = BuiltInRegistries.BLOCK.get(
                new ResourceLocation(
                    "gtlcore", "component_assembly_line_casing_" + CAL_TIERS[i]
                )
            );
            if (block != Blocks.AIR) {
                list.add(block);
            }
        }
        if (list.isEmpty()) {
            // gtlcore 缺失 / 方块未注册：回落到钢制机壳，避免整台机器无法成形。
            list.add(GTBlocks.CASING_STEEL_SOLID.get());
        }
        return Predicates.blocks(list.toArray(new Block[0]));
    }

    private static Block block(String id, Block fallback) {
        Block block = BuiltInRegistries.BLOCK.get(new ResourceLocation(id));
        return block == Blocks.AIR ? fallback : block;
    }

    private static final String[][] FULL_SLICES = {
        {
            " ccccccccccccccccccccccccccc ",
            " c         c     c         c ",
            " c         c     c         c ",
            " c         c     c         c ",
            " c         c     c         c ",
            " ccccccccccccccccccccccccccc ",
        },
        {
            "QdddddddddddddddddddddddddddQ",
            "QhmmmmmmmmhdhnnnhdhmmmmmmmmhQ",
            "QhmmmmmmmmhdhnnnhdhmmmmmmmmhQ",
            "QhmmmmmmmmhdhnnnhdhmmmmmmmmhQ",
            "QdddddddddddddddddddddddddddQ",
            " cffc  cffc cfffc cffc  cffc ",
        },
        {
            "QeeeeeeeeeedeeeeedeeeeeeeeeeQ",
            "b                           b",
            "Q          j     j          Q",
            "b                           b",
            "QdhhddddhhdddhdhdddhhddddhhdQ",
            " chhc  chhc chfhc chhc  chhc ",
        },
        {
            "QffffffffffdfffffdffffffffffQ",
            "biiiiiiiiii  p p  iiiiiiiiiib",
            "Q          j p p j          Q",
            "bjjjjjjjjjj       jjjjjjjjjjb",
            "QdhhddddhhdddhdhdddhhddddhhdQ",
            " chhc  chhc chfhc chhc  chhc ",
        },
        {
            "QggggggggggdgggggdggggggggggQ",
            "b                           b",
            "QggggggggggjgggggjggggggggggQ",
            "b                           b",
            "QdhhddddhhdddhdhdddhhddddhhdQ",
            " chhc  chhc chfhc chhc  chhc ",
        },
        {
            "QffffffffffdfffffdffffffffffQ",
            "biiiiiiiiii  p p  iiiiiiiiiib",
            "Q          j p p j          Q",
            "bjjjjjjjjjj       jjjjjjjjjjb",
            "QdhhddddhhdddhdhdddhhddddhhdQ",
            " chhc  chhc chfhc chhc  chhc ",
        },
        {
            "QeeeeeeeeeedeeeeedeeeeeeeeeeQ",
            "b                           b",
            "Q          j     j          Q",
            "b                           b",
            "QdhhddddhhdddhdhdddhhddddhhdQ",
            " chhc  chhc chfhc chhc  chhc ",
        },
        {
            "QddddddddddAaaaaaAddddddddddQ",
            "Qhdo oo odhACDDDCAhdo oo odhQ",
            "Qhdo oo odhACDDDCAhdo oo odhQ",
            "Qhd      dhACDDDCAhd      dhQ",
            "QddddddddddAAAAAAAddddddddddQ",
            " cffc  cffc cfffc cffc  cffc ",
        },
        {
            " ckkkkkkkkcaAEEEAackkkkkkkkc ",
            " cko oo okcFG   GFcko oo okc ",
            " cko oo okcFG   GFcko oo okc ",
            " ckkkkkkkkcFG   GFckkkkkkkkc ",
            " cc      ccAACACAAcc      cc ",
            " ccccccccccccccccccccccccccc ",
        },
        {
            " ckffffffkcaAEEEAackffffffkc ",
            "  Lo oo oL FHI IHF Lo oo oL  ",
            "  Lo oo oL FJI IJF Lo oo oL  ",
            "  knnnnnnk FG   GF knnnnnnk  ",
            "  c      c AACACAA c      c  ",
            "                             ",
        },
        {
            " ckffffffkcaAEEEAackffffffkc ",
            "  Lo oo oL FG   GF Lo oo oL  ",
            "  Lo oo oL FG   GF Lo oo oL  ",
            "  knnnnnnk FG   GF knnnnnnk  ",
            "  c      c AACACAA c      c  ",
            "                             ",
        },
        {
            " ckffffffkcAaaSaaAckffffffkc ",
            "  L      L ACDDDCA L      L  ",
            "  L      L ACDDDCA L      L  ",
            "  knnnnnnk ACDDDCA knnnnnnk  ",
            "  c      c AAAAAAA c      c  ",
            "                             ",
        },
        {
            " ckkkkkkkkc       ckkkkkkkkc ",
            "  knnnnnnk         knnnnnnk  ",
            "  knnnnnnk         knnnnnnk  ",
            "  kkkkkkkk         kkkkkkkk  ",
            "                             ",
            "                             ",
        },
    };
}
