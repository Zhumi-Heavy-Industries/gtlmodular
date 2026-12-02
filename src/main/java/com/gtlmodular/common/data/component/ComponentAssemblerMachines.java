package com.gtlmodular.common.data.component;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.OverclockingLogic;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.component.ComponentAssemblerMachine;

import java.util.stream.IntStream;

public final class ComponentAssemblerMachines {

    private static final ResourceLocation COMPONENT_ASSEMBLY_LINE_TYPE = new ResourceLocation(
        "gtceu", "component_assembly_line"
    );

    private static final ResourceLocation CASING_TEXTURE = new ResourceLocation(
        "gtceu", "block/casings/solid/machine_casing_solid_steel"
    );

    public static MultiblockMachineDefinition COMPONENT_ASSEMBLER;

    private ComponentAssemblerMachines() {}

    public static void register() {
        GTRecipeType recipeType = GTRegistries.RECIPE_TYPES.get(COMPONENT_ASSEMBLY_LINE_TYPE);
        if (recipeType == null) {
            GTLModular.LOGGER.warn("[gtlmodular] 跳过部件组装机：配方表 {} 未注册", COMPONENT_ASSEMBLY_LINE_TYPE);
            return;
        }

        COMPONENT_ASSEMBLER = GTLModularMachines.REGISTRATE
            .multiblock(
                "component_assembler",
                holder -> new ComponentAssemblerMachine(
                    holder,
                    () -> ComponentAssemblerStructures.buildFull(
                        COMPONENT_ASSEMBLER
                    ),
                    ComponentAssemblerStructures::fullSlices,
                    ComponentAssemblerStructures::isTier2Cell
                )
            )
            .rotationState(RotationState.ALL)
            .tier(GTValues.IV)
            .recipeType(recipeType)
            .recipeModifier(
                GTRecipeModifiers.ELECTRIC_OVERCLOCK.apply(
                    OverclockingLogic.NON_PERFECT_OVERCLOCK
                )
            )
            .appearanceBlock(GTBlocks.CASING_STEEL_SOLID)
            .pattern(ComponentAssemblerStructures::buildFull)
            .workableCasingRenderer(
                CASING_TEXTURE,
                new ResourceLocation(
                    GTLModular.MOD_ID, "block/multiblock/component_assembler"
                )
            )
            .langValue("部件组装机")
            .tooltips(
                IntStream.of(0, 1, 4)
                    .mapToObj(
                        i -> Component.translatable(
                            "gtlmodular.component_assembler.tooltip." + i
                        )
                    )
                    .toArray(Component[]::new)
            )
            .register();
    }
}
