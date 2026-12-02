package com.gtlmodular.common.data.pcb;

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

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;

final class SmallPcbFactoryStructures {

    static final int WIDTH = 17;
    static final int HEIGHT = 10;
    static final int LENGTH = 15;

    private SmallPcbFactoryStructures() {}

    private static final String[][] SLICES = {
        {
            "ibbbi  clllc     ",
            "ieeei  c   c     ",
            "ieeei  c   c     ",
            "ieeei  c   c     ",
            "i   i  c   c     ",
            "       c   c     ",
            "       c   c     ",
            "       c   c     ",
            "       c   c     ",
            "       clllc     ",
        },
        {
            "bbbbb  lllll     ",
            "e   e   lll      ",
            "e   e   lll      ",
            "e   e   lll      ",
            " bbb    lll      ",
            "        lll      ",
            "        lll      ",
            "        lll      ",
            "        lll      ",
            "       lllll     ",
        },
        {
            "bbbbb  lllll     ",
            "e   e   l l      ",
            "e   e   l l      ",
            "e   e   l l      ",
            " bbb    l l      ",
            "  b     l l      ",
            "  b     l l      ",
            "        l l      ",
            "        l l      ",
            "       lllll     ",
        },
        {
            "bbbbb  lllllg    ",
            "e   e   lll      ",
            "e   e   lll      ",
            "e   e   lll      ",
            " bbb    lll      ",
            "        lll      ",
            "  b     lll      ",
            "        lll      ",
            "        lll      ",
            "       lllll     ",
        },
        {
            "ibbbi  clllcghddh",
            "ieeei  c   c hddh",
            "ieeei  c   c hddh",
            "ieeei  c   c     ",
            "i   i  c   c     ",
            "       c   c     ",
            "  b    c   c     ",
            "       c   c     ",
            "       c   c     ",
            "       clllc     ",
        },
        {
            "            gdddd",
            "             d  d",
            "             d  d",
            "             hddh",
            "             hddh",
            "                 ",
            "  b              ",
            "                 ",
            "                 ",
            "                 ",
        },
        {
            "      ijjjjjidddd",
            "      ijjjjjid  d",
            "      ijjjjjid  d",
            "      ijjjjjid  d",
            "      i     id  d",
            "             hddh",
            "  b              ",
            "                 ",
            "                 ",
            "                 ",
        },
        {
            "ibbbi jkkkkkjdddd",
            "ieeei j     jd  d",
            "ieeei j     jd  d",
            "ieeei j     jd  d",
            "i   i jjjjjjjd  d",
            "      i     idddd",
            "  b          hddh",
            "                 ",
            "                 ",
            "                 ",
        },
        {
            "bbbbb jkkkkkjdddd",
            "e   e j     jd  d",
            "e   e j     jd  d",
            "e   e j     jd  d",
            " bbb  jjjjjjjd  d",
            "      i     idddd",
            "  b          hddh",
            "                 ",
            "                 ",
            "                 ",
        },
        {
            "bbbbbgjkkkkkjdddd",
            "e   e j     jd  d",
            "e   e j     jd  d",
            "e   e j     jd  d",
            " bbb  jjjjjjjd  d",
            "  b   iiiiiiidddd",
            "  b          hddh",
            "                 ",
            "                 ",
            "                 ",
        },
        {
            "bbbbb jkkkkkjdddd",
            "e   e j     jd  d",
            "e   e j     jd  d",
            "e   e j     jd  d",
            " bbb  jeeeeejd  d",
            "      i     idddd",
            "             hddh",
            "                 ",
            "                 ",
            "                 ",
        },
        {
            "ibbbi jkkkkkjdddd",
            "ieeei j     jd  d",
            "ieeei j     jd  d",
            "ieeei j     jd  d",
            "i   i jeeeeejd  d",
            "      i     idddd",
            "             hddh",
            "                 ",
            "                 ",
            "                 ",
        },
        {
            "      ijjajjidddd",
            "      ieeeeeid  d",
            "      ieeeeeid  d",
            "      ieeeeeid  d",
            "      iiiiiiid  d",
            "             hddh",
            "                 ",
            "                 ",
            "                 ",
            "                 ",
        },
        {
            "             dddd",
            "             d  d",
            "             d  d",
            "             hddh",
            "             hddh",
            "                 ",
            "                 ",
            "                 ",
            "                 ",
            "                 ",
        },
        {
            "             hddh",
            "             hddh",
            "             hddh",
            "                 ",
            "                 ",
            "                 ",
            "                 ",
            "                 ",
            "                 ",
            "                 ",
        },
    };

    static BlockPattern build(MultiblockMachineDefinition definition) {
        FactoryBlockPattern pattern = FactoryBlockPattern.start();
        for (String[] slice : SLICES) {
            pattern.aisle(slice);
        }

        // 那个重载虽然当前版本（GTCEu 1.4.4 字节码核对）只展开 energyIn/Out + itemsIn/Out + fluidsIn/Out，
        TraceabilityPredicate shell = Predicates.blocks(GCyMBlocks.CASING_WATERTIGHT.get())
            .setMinGlobalLimited(60)
            .or(
                Predicates.abilities(
                    PartAbility.IMPORT_ITEMS,
                    PartAbility.EXPORT_ITEMS,
                    PartAbility.IMPORT_FLUIDS,
                    PartAbility.EXPORT_FLUIDS,
                    PartAbility.INPUT_ENERGY
                )
            )
            .or(Predicates.abilities(PartAbility.MAINTENANCE).setExactLimit(1))
            .or(
                Predicates.abilities(ThreadHatchMachines.THREAD_HATCH)
                    .setMaxGlobalLimited(1)
            )
            .or(OverclockHatches.predicate())
            .or(AccelerateHatches.predicate());

        pattern.where('a', Predicates.controller(Predicates.blocks(definition.get())));
        pattern.where('j', shell);
        pattern.where('b', Predicates.blocks(GTBlocks.CASING_STAINLESS_CLEAN.get()));
        pattern.where(
            'c',
            Predicates.blocks(
                ChemicalHelper.getBlock(TagPrefix.frameGt, GTMaterials.BlueSteel)
            )
        );
        pattern.where(
            'd',
            Predicates.blocks(
                byId(
                    "gtlcore",
                    "antifreeze_heatproof_machine_casing",
                    GTBlocks.CASING_STAINLESS_CLEAN.get()
                )
            )
        );
        pattern.where('e', Predicates.blocks(GTBlocks.CASING_LAMINATED_GLASS.get()));
        pattern.where('g', Predicates.blocks(GTBlocks.CASING_POLYTETRAFLUOROETHYLENE_PIPE.get()));
        pattern.where(
            'h',
            Predicates.blocks(ChemicalHelper.getBlock(TagPrefix.frameGt, GTMaterials.Ultimet))
        );
        pattern.where(
            'i',
            Predicates.blocks(
                ChemicalHelper.getBlock(TagPrefix.frameGt, GTMaterials.HSLASteel)
            )
        );
        pattern.where('k', Predicates.blocks(GCyMBlocks.CASING_STRESS_PROOF.get()));
        pattern.where('l', Predicates.blocks(GTBlocks.CASING_STAINLESS_EVAPORATION.get()));
        pattern.where(' ', Predicates.any());
        return pattern.build();
    }

    private static Block byId(String namespace, String path, Block fallback) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(namespace, path));
        return block == null || block == Blocks.AIR ? fallback : block;
    }
}
