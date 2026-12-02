package com.gtlmodular.common.data.pcb;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GCyMBlocks;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.pcb.SmallPcbFactoryMachine;

public final class SmallPcbFactoryMachines {

    private static final ResourceLocation PCB_FACTORY_RECIPES = new ResourceLocation("gtceu", "pcb_factory");

    private static final ResourceLocation CASING_TEXTURE = new ResourceLocation(
        "gtceu", "block/casings/gcym/watertight_casing"
    );
    private static final ResourceLocation OVERLAY_TEXTURE = new ResourceLocation(
        "gtceu", "block/multiblock/gcym/large_maceration_tower"
    );

    public static MultiblockMachineDefinition SMALL_PCB_FACTORY;

    private SmallPcbFactoryMachines() {}

    public static void register() {
        GTRecipeType recipeType = GTRegistries.RECIPE_TYPES.get(PCB_FACTORY_RECIPES);
        if (recipeType == null) {
            GTLModular.LOGGER.warn("[gtlmodular] 跳过小型PCB工厂：配方表 {} 未注册", PCB_FACTORY_RECIPES);
            return;
        }

        SMALL_PCB_FACTORY = GTLModularMachines.REGISTRATE
            .multiblock("small_pcb_factory", SmallPcbFactoryMachine::new)
            .rotationState(RotationState.NON_Y_AXIS)
            .allowExtendedFacing(false)
            .tier(GTValues.EV)
            .recipeType(recipeType)
            .recipeModifier(
                GTRecipeModifiers.ELECTRIC_OVERCLOCK.apply(
                    OverclockingLogic.NON_PERFECT_OVERCLOCK
                )
            )
            .appearanceBlock(GCyMBlocks.CASING_WATERTIGHT)
            .pattern(SmallPcbFactoryStructures::build)
            .workableCasingRenderer(CASING_TEXTURE, OVERLAY_TEXTURE)
            .langValue("小型PCB工厂")
            .tooltips(
                Component.translatable("gtlmodular.small_pcb_factory.tooltip.0"),
                Component.translatable("gtlmodular.small_pcb_factory.tooltip.1"),
                Component.translatable("gtlmodular.small_pcb_factory.tooltip.2")
            )
            .register();
    }
}
