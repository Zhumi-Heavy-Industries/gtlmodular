package com.gtlmodular.common.data.fieldforge;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.RotationState;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.data.GTLModularMachines;
import com.gtlmodular.common.machine.fieldforge.FieldExtruderFactoryMachine;
import com.gtlmodular.common.machine.fuel.OverclockProfiles;

import java.util.ArrayList;
import java.util.List;

public final class FieldExtruderFactoryMachines {

    public static final ResourceLocation CASING_TEXTURE = new ResourceLocation(
        "gtceu", "block/casings/hpca/high_power_casing"
    );
    public static final ResourceLocation OVERLAY_TEXTURE = new ResourceLocation(
        GTLModular.MOD_ID, "block/multiblock/general1"
    );

    public static MultiblockMachineDefinition FIELD_EXTRUDER_FACTORY;

    private FieldExtruderFactoryMachines() {}

    public static void register() {
        List<GTRecipeType> types = new ArrayList<>();
        GTRecipeType partsType = FieldExtruderPartsRecipeTypes.RECIPES();
        if (partsType == null) {
            GTLModular.LOGGER.warn("[gtlmodular] 跳过力场压模零件工厂：零部件加工配方表未注册");
            return;
        }
        types.add(partsType);

        FIELD_EXTRUDER_FACTORY = GTLModularMachines.REGISTRATE
            .multiblock("field_extruder_factory", FieldExtruderFactoryMachine::new)
            .rotationState(RotationState.NON_Y_AXIS)
            .tier(GTValues.UEV)
            .recipeTypes(types.toArray(new GTRecipeType[0]))
            .recipeModifier(
                (machine, recipe, params, result) -> OverclockProfiles.apply(machine, recipe, params, result)
            )
            .appearanceBlock(FieldExtruderFactoryMachines::appearanceBlock)
            .pattern(FieldExtruderFactoryStructures::build)
            .workableCasingRenderer(CASING_TEXTURE, OVERLAY_TEXTURE)
            .langValue("力场压模零件工厂")
            .tooltips(
                Component.translatable(
                    "gtlmodular.field_extruder_factory.tooltip.0"
                ),
                Component.translatable(
                    "gtlmodular.field_extruder_factory.tooltip.7"
                ),
                Component.translatable(
                    "gtlmodular.field_extruder_factory.tooltip.8"
                ),
                Component.translatable(
                    "gtlmodular.field_extruder_factory.tooltip.11"
                ),
                Component.translatable(
                    "gtlmodular.field_extruder_factory.tooltip.12"
                )
            )
            .register();
    }

    private static Block appearanceBlock() {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("gtceu", "high_power_casing"));
        if (block == null || block == Blocks.AIR) {

            return FieldExtruderFactoryBlocks.HIGH_PRESSURE_RESISTANT_CASING.get();
        }
        return block;
    }
}
