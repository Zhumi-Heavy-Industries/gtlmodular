package com.gtlmodular.common.data.petrochem;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTRecipeModifiers;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.data.woodfactory.WoodFactoryBlocks;
import com.gtlmodular.common.machine.fuel.OverclockProfiles;
import com.gtlmodular.common.machine.petrochem.FuelRefiningComplexMachine;
import com.gtlmodular.common.machine.petrochem.PetrochemicalPlantMachine;

public final class PetrochemMachines {

    public static final ResourceLocation CASING_TEXTURE = new ResourceLocation(
        "gtceu", "block/casings/hpca/high_power_casing"
    );
    public static final ResourceLocation PETROCHEM_OVERLAY = new ResourceLocation(
        "gtceu", "block/multiblock/fusion_reactor"
    );
    public static final ResourceLocation FUEL_OVERLAY = new ResourceLocation(
        "gtceu", "block/multiblock/gcym/large_brewer"
    );

    public static MultiblockMachineDefinition PETROCHEMICAL_PLANT;
    public static MultiblockMachineDefinition FUEL_REFINING_COMPLEX;

    private PetrochemMachines() {}

    public static void register() {
        registerPetrochemicalPlant();
        registerFuelRefiningComplex();
    }

    private static void registerPetrochemicalPlant() {
        GTRecipeType recipeType = GTRegistries.RECIPE_TYPES.get(new ResourceLocation("gtceu", "petrochemical_plant"));
        if (recipeType == null) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 跳过集成石油化工处理工厂：配方表 gtceu:petrochemical_plant " + "未注册（gtlcore 缺失？）"
            );
            return;
        }

        PETROCHEMICAL_PLANT = GTLModularMachines.REGISTRATE
            .multiblock(
                "petrochemical_plant",
                holder -> new PetrochemicalPlantMachine(
                    holder,
                    () -> PetrochemicalPlantStructures.buildUpgraded(
                        PETROCHEMICAL_PLANT
                    ),
                    PetrochemicalPlantStructures::upgradedSlices,
                    "!#$%&()*123456789"
                )
            )
            .rotationState(RotationState.NON_Y_AXIS)
            .tier(GTValues.UEV)
            .recipeType(recipeType)
            .recipeModifier(
                (machine, recipe, params, result) -> OverclockProfiles.apply(machine, recipe, params, result)
            )
            .appearanceBlock(PetrochemMachines::appearanceBlock)
            .pattern(PetrochemicalPlantStructures::buildUpgraded)
            .workableCasingRenderer(CASING_TEXTURE, PETROCHEM_OVERLAY)
            .langValue("集成石油化工处理工厂")
            .tooltips(tooltips("petrochemical_plant", 0, 7))
            .register();
    }

    private static void registerFuelRefiningComplex() {
        GTRecipeType recipeType = GTRegistries.RECIPE_TYPES.get(new ResourceLocation("gtceu", "fuel_refining"));
        if (recipeType == null) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 跳过燃料精炼复合体：配方表 gtceu:fuel_refining " + "未注册（gtlcore 缺失？）"
            );
            return;
        }

        FUEL_REFINING_COMPLEX = GTLModularMachines.REGISTRATE
            .multiblock(
                "fuel_refining_complex",
                holder -> new FuelRefiningComplexMachine(
                    holder,
                    () -> FuelRefiningComplexStructures.buildUpgraded(
                        FUEL_REFINING_COMPLEX
                    ),
                    FuelRefiningComplexStructures::upgradedSlices,
                    "!#$013456789"
                )
            )
            .rotationState(RotationState.NON_Y_AXIS)
            .tier(GTValues.UEV)
            .recipeType(recipeType)
            .recipeModifier(GTRecipeModifiers::ebfOverclock)
            .appearanceBlock(PetrochemMachines::appearanceBlock)
            .pattern(FuelRefiningComplexStructures::buildUpgraded)
            .workableCasingRenderer(CASING_TEXTURE, FUEL_OVERLAY)
            .langValue("燃料精炼复合体")
            .tooltips(tooltips("fuel_refining_complex", 0, 2))
            .register();
    }

    private static Component[] tooltips(String machine, int... lines) {
        Component[] result = new Component[lines.length];
        for (int i = 0; i < lines.length; i++) {
            result[i] = Component.translatable("gtlmodular." + machine + ".tooltip." + lines[i]);
        }
        return result;
    }

    private static Block appearanceBlock() {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("gtceu", "high_power_casing"));
        if (block == null || block == Blocks.AIR) {

            return WoodFactoryBlocks.PRESSURE_CONTAINMENT_CASING.get();
        }
        return block;
    }
}
