package com.gtlmodular.common.data.print;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.pattern.BlockPattern;
import com.gregtechceu.gtceu.api.pattern.FactoryBlockPattern;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.pattern.TraceabilityPredicate;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.data.fuel.AccelerateHatches;
import com.gtlmodular.common.data.fuel.OverclockHatches;
import com.gtlmodular.common.data.thread.ThreadHatchMachines;
import com.gtlmodular.common.machine.print.DisposableToolPrinterMachine;
import com.gtlmodular.common.machine.print.DisposableToolPrinterMultiblockMachine;

public final class DisposableToolPrintMachines {

    public static MachineDefinition LV_PRINTER;
    public static MachineDefinition MV_PRINTER;
    public static MultiblockMachineDefinition PRINTING_ARRAY;

    private DisposableToolPrintMachines() {}

    public static void register() {
        registerSingleBlocks();
        registerArray();
    }

    private static void registerSingleBlocks() {
        LV_PRINTER = GTLModularMachines.REGISTRATE
            .machine(
                "lv_disposable_tool_printer",
                holder -> new DisposableToolPrinterMachine(holder, 1)
            )
            .rotationState(RotationState.NON_Y_AXIS)
            .recipeType(DisposableToolPrintTypes.DISPOSABLE_TOOL_PRINTING)
            .recipeModifier(
                GTRecipeModifiers.ELECTRIC_OVERCLOCK.apply(
                    OverclockingLogic.NON_PERFECT_OVERCLOCK
                )
            )
            .editableUI(
                SimpleTieredMachine.EDITABLE_UI_CREATOR.apply(
                    DisposableToolPrintTypes.id("lv_disposable_tool_printer"),
                    DisposableToolPrintTypes.DISPOSABLE_TOOL_PRINTING
                )
            )
            .workableTieredHullRenderer(
                DisposableToolPrintTypes.id(
                    "block/machines/disposable_tool_printer"
                )
            )
            .tier(1)
            .langValue("基础3D工具打印机")
            .tooltips(singleTooltips(1))
            .register();

        MV_PRINTER = GTLModularMachines.REGISTRATE
            .machine(
                "mv_disposable_tool_printer",
                holder -> new DisposableToolPrinterMachine(holder, 2)
            )
            .rotationState(RotationState.NON_Y_AXIS)
            .recipeType(DisposableToolPrintTypes.DISPOSABLE_TOOL_PRINTING)
            .recipeModifier(
                GTRecipeModifiers.ELECTRIC_OVERCLOCK.apply(
                    OverclockingLogic.NON_PERFECT_OVERCLOCK
                )
            )
            .editableUI(
                SimpleTieredMachine.EDITABLE_UI_CREATOR.apply(
                    DisposableToolPrintTypes.id("mv_disposable_tool_printer"),
                    DisposableToolPrintTypes.DISPOSABLE_TOOL_PRINTING
                )
            )
            .workableTieredHullRenderer(
                DisposableToolPrintTypes.id(
                    "block/machines/disposable_tool_printer_mv"
                )
            )
            .tier(2)
            .langValue("进阶3D工具打印机")
            .tooltips(singleTooltips(2))
            .register();
    }

    private static Component[] singleTooltips(int tier) {
        Component[] standard = GTMachines.workableTiered(
            tier,
            GTValues.V[tier],
            GTValues.V[tier] * 64L,
            DisposableToolPrintTypes.DISPOSABLE_TOOL_PRINTING,
            DisposableToolPrinterMachine.TANK_SIZE.apply(tier),
            true
        );
        Component[] out = new Component[standard.length + 1];
        out[0] = Component.literal("§7NBT去死！");
        System.arraycopy(standard, 0, out, 1, standard.length);
        return out;
    }

    private static void registerArray() {
        PRINTING_ARRAY = GTLModularMachines.REGISTRATE
            .multiblock(
                "disposable_tool_printing_array",
                holder -> new DisposableToolPrinterMultiblockMachine(holder)
            )
            .rotationState(RotationState.ALL)
            .recipeType(DisposableToolPrintTypes.DISPOSABLE_TOOL_PRINTING)
            .recipeModifier(
                GTRecipeModifiers.ELECTRIC_OVERCLOCK.apply(
                    OverclockingLogic.NON_PERFECT_OVERCLOCK
                )
            )
            .appearanceBlock(GTBlocks.CASING_TITANIUM_STABLE)
            .pattern(DisposableToolPrintMachines::arrayPattern)
            .workableCasingRenderer(
                new ResourceLocation(
                    "gtceu",
                    "block/casings/solid/machine_casing_stable_titanium"
                ),
                DisposableToolPrintTypes.id(
                    "block/multiblock/disposable_tool_printer"
                )
            )
            .langValue("3D打印阵列")
            .tooltips(
                Component.translatable(
                    "gtlmodular.print.tooltip.array.0",
                    DisposableToolPrinterMultiblockMachine.THREADS
                ),
                Component.translatable("gtlmodular.print.tooltip.array.1"),
                Component.translatable("gtlmodular.print.tooltip.structure_source")
            )
            .register();
    }

    private static BlockPattern arrayPattern(MultiblockMachineDefinition definition) {
        TraceabilityPredicate casing = casing(definition);
        FactoryBlockPattern pattern = FactoryBlockPattern.start()
            .aisle(
                "AAAAA", "ABBBA", "AAAAA", "CEEEC", "CEEEC", "CEEEC", "CCCCC",
                "     "
            )
            .aisle(
                "ACCCA", "BBBBB", "B   B", "C   C", "E   E", "E   E", "CFFFC",
                " D D "
            )
            .aisle(
                "ACCCA", "BBBBB", "BFFFB", "CG GC", "E G E", "E G E", "CFIFC",
                " D D "
            )
            .aisle(
                "ACCCA", "BBBBB", "BFFFB", "CGGGC", "E   E", "E   E", "CFIFC",
                " D D "
            )
            .aisle(
                "ACCCA", "CBBBC", "CBBBC", "CCCCC", "C   C", "C   C", "CCICC",
                " D D "
            )
            .aisle(
                "ACCCA", "DCCCD", "DCICD", "DCICD", "DCICD", "DCICD", "DCICD",
                "DD DD"
            )
            .aisle(
                "AAAAA", " AHA ", " AAA ", " CCC ", " CCC ", " CCC ", " CCC ",
                "     "
            );
        pattern = pattern.where('H', Predicates.controller(Predicates.blocks(definition.get())));
        pattern = pattern.where('A', casing);
        pattern = pattern.where('B', Predicates.blocks(GTBlocks.CASING_STAINLESS_CLEAN.get()));
        pattern = pattern.where('C', Predicates.blocks(GTBlocks.CASING_TITANIUM_STABLE.get()));
        pattern = pattern.where('D', Predicates.frames(GTMaterials.StainlessSteel));
        pattern = pattern.where('E', Predicates.blocks(GTBlocks.CASING_TEMPERED_GLASS.get()));
        pattern = pattern.where('F', Predicates.blocks(GTBlocks.CASING_STAINLESS_CLEAN.get()));
        pattern = pattern.where('G', Predicates.blocks(Blocks.IRON_BARS));
        pattern = pattern.where('I', Predicates.blocks(GTBlocks.CASING_TITANIUM_PIPE.get()));
        pattern = pattern.where(' ', Predicates.air());
        return pattern.build();
    }

    private static TraceabilityPredicate casing(MultiblockMachineDefinition definition) {
        return Predicates.blocks(GTBlocks.CASING_TITANIUM_STABLE.get())
            .or(Predicates.autoAbilities(definition.getRecipeTypes()))
            .or(Predicates.autoAbilities(true, false, true))
            .or(Predicates.abilities(ThreadHatchMachines.THREAD_HATCH).setMaxGlobalLimited(1))
            .or(OverclockHatches.predicate())
            .or(AccelerateHatches.predicate());
    }
}
