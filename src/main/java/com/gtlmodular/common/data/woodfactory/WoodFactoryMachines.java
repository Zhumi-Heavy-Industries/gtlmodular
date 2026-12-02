package com.gtlmodular.common.data.woodfactory;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.fuel.OverclockProfiles;
import com.gtlmodular.common.machine.woodfactory.WoodBiomassFactoryMachine;

public final class WoodFactoryMachines {

    public static final ResourceLocation CASING_TEXTURE = new ResourceLocation(
        "gtceu", "block/casings/hpca/high_power_casing"
    );
    public static final ResourceLocation OVERLAY_TEXTURE = new ResourceLocation(
        "gtceu", "block/multiblock/blast_furnace"
    );

    public static MultiblockMachineDefinition WOOD_BIOMASS_FACTORY;

    private WoodFactoryMachines() {}

    public static void register() {
        GTRecipeType recipeType = GTRegistries.RECIPE_TYPES.get(WoodFactoryRecipeTypes.WOOD_DISTILLATION_ID);
        if (recipeType == null) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 跳过集成木质生物质工厂：配方表 {} 未注册",
                WoodFactoryRecipeTypes.WOOD_DISTILLATION_ID
            );
            return;
        }

        WOOD_BIOMASS_FACTORY = GTLModularMachines.REGISTRATE
            .multiblock(
                "wood_biomass_factory",
                holder -> new WoodBiomassFactoryMachine(
                    holder,
                    () -> WoodFactoryStructures.buildUpgraded(
                        WOOD_BIOMASS_FACTORY
                    ),
                    WoodFactoryStructures::upgradedSlices,
                    "!#$%&012356789"
                )
            )
            .rotationState(RotationState.NON_Y_AXIS)
            .tier(GTValues.UEV)
            .recipeType(recipeType)
            .recipeModifier(
                (machine, recipe, params, result) -> OverclockProfiles.apply(machine, recipe, params, result)
            )
            .appearanceBlock(WoodFactoryMachines::appearanceBlock)
            .pattern(WoodFactoryStructures::buildUpgraded)
            .workableCasingRenderer(CASING_TEXTURE, OVERLAY_TEXTURE)
            .langValue("集成木质生物质工厂")
            .tooltips(
                Component.translatable("gtlmodular.wood_biomass_factory.tooltip.0"),
                Component.translatable("gtlmodular.wood_biomass_factory.tooltip.7")
            )
            .register();
    }

    private static Block appearanceBlock() {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("gtceu", "high_power_casing"));
        if (block == null || block == Blocks.AIR) {

            return WoodFactoryBlocks.PRESSURE_CONTAINMENT_CASING.get();
        }
        return block;
    }
}
