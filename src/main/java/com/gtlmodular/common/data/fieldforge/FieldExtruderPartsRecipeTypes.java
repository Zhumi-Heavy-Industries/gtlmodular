package com.gtlmodular.common.data.fieldforge;

import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.recipe.GTRecipeSerializer;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTSoundEntries;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeType;

import com.gtlmodular.GTLModular;
import com.lowdragmc.lowdraglib.gui.texture.ProgressTexture;

public final class FieldExtruderPartsRecipeTypes {

    public static final int MAX_OUTPUTS = 12;

    public static final int MAX_FLUID_INPUTS = 1;

    private static final String GROUP_MULTIBLOCK = "multiblock";

    private static GTRecipeType type;

    private FieldExtruderPartsRecipeTypes() {}

    public static GTRecipeType RECIPES() {
        return type;
    }

    public static ResourceLocation id() {
        return new ResourceLocation(GTLModular.MOD_ID, "field_extruder_parts");
    }

    public static void onRecipeTypeRegisterEvent(
        GTCEuAPI.RegisterEvent<ResourceLocation, GTRecipeType> event
    ) {
        if (type != null) {

            return;
        }
        type = new GTRecipeType(id(), GROUP_MULTIBLOCK, new RecipeType<?>[0]);
        type.setEUIO(IO.IN);
        type.setMaxIOSize(1, MAX_OUTPUTS, MAX_FLUID_INPUTS, 0);
        type.setMaxTooltips(4);
        type.setXEIVisible(true);
        type.setProgressBar(
            GuiTextures.PROGRESS_BAR_ARROW, ProgressTexture.FillDirection.LEFT_TO_RIGHT
        );
        type.setSound(GTSoundEntries.ASSEMBLER);

        GTRegistries.register(BuiltInRegistries.RECIPE_TYPE, type.registryName, type);
        GTRegistries.register(
            BuiltInRegistries.RECIPE_SERIALIZER, type.registryName, new GTRecipeSerializer()
        );
        GTRegistries.RECIPE_TYPES.register(type.registryName, type);
    }
}
