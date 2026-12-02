package com.gtlmodular.common.data.hpfc;

import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.hpfc.HyperdimensionalPlasmaFusionCoreMachine;
import org.gtlcore.gtlcore.common.data.GTLBlocks;
import org.gtlcore.gtlcore.common.data.machines.AdvancedMultiBlockMachineA;

public final class HpfcMachines {

    private static final String STRUCTURE_SOURCE = "tooltip.gtlcore.structure.source";

    public static final ResourceLocation CASING_TEXTURE = new ResourceLocation(
        "gtlcore", "block/casings/dimensionally_transcendent_casing"
    );
    public static final ResourceLocation OVERLAY_TEXTURE = new ResourceLocation(
        "gtceu", "block/multiblock/dimensionally_transcendent_plasma_forge"
    );

    public static MultiblockMachineDefinition HYPERDIMENSIONAL_PLASMA_FUSION_CORE;

    private HpfcMachines() {}

    public static void register() {
        HpfcBlocks.init();
        MultiblockMachineDefinition forge = AdvancedMultiBlockMachineA.DIMENSIONALLY_TRANSCENDENT_PLASMA_FORGE;
        RecipeModifier threadedOverclock = GTRecipeModifiers.ELECTRIC_OVERCLOCK.apply(
            OverclockingLogic.PERFECT_OVERCLOCK_SUBTICK
        );

        HYPERDIMENSIONAL_PLASMA_FUSION_CORE = GTLModularMachines.REGISTRATE
            .multiblock("hyperdimensional_plasma_fusion_core", HyperdimensionalPlasmaFusionCoreMachine::new)
            .langValue("高维等离子聚变核心")
            .rotationState(RotationState.NON_Y_AXIS)
            .allowExtendedFacing(forge.isAllowExtendedFacing())
            .recipeTypes(forge.getRecipeTypes())
            .recipeModifier((machine, recipe, params, result) -> {
                // The thread engine applies the parallel hatch when it budgets a batch.
                RecipeModifier modifier = machine instanceof HyperdimensionalPlasmaFusionCoreMachine core &&
                    core.hasThreadHatch() ? threadedOverclock : forge.getRecipeModifier();
                return modifier.apply(machine, recipe, params, result);
            }, forge.isAlwaysTryModifyRecipe())
            .beforeWorking(forge.getBeforeWorking())
            .additionalDisplay(forge.getAdditionalDisplay())
            .tooltipBuilder((stack, lines) -> {
                int start = lines.size();
                forge.getTooltipBuilder().accept(stack, lines);
                lines.subList(start, lines.size()).removeIf(
                    line -> line.getContents() instanceof TranslatableContents text &&
                        STRUCTURE_SOURCE.equals(text.getKey())
                );
                lines.add(Component.translatable("gtlmodular.hyperdimensional_plasma_fusion_core.tooltip.hatches"));
                lines.add(Component.translatable(STRUCTURE_SOURCE, "GTO"));
            })
            .appearanceBlock(GTLBlocks.DIMENSIONALLY_TRANSCENDENT_CASING)
            .pattern(HpfcStructures::build)
            .workableCasingRenderer(CASING_TEXTURE, OVERLAY_TEXTURE)
            .register();
    }
}
