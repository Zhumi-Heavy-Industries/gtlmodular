package com.gtlmodular.common.data.print;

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

import java.util.LinkedHashMap;
import java.util.Map;

public final class DisposableToolPrintTypes {

    private static final String GROUP_MULTIBLOCK = "multiblock";

    private static final Map<ResourceLocation, GTRecipeType> INDEX = new LinkedHashMap<>();
    private static boolean registered;

    public static final GTRecipeType DISPOSABLE_TOOL_PRINTING = type("disposable_tool_printing", 1, 1, 1, 0)
        .setProgressBar(
            GuiTextures.PROGRESS_BAR_ARROW,
            ProgressTexture.FillDirection.LEFT_TO_RIGHT
        )
        .setSound(GTSoundEntries.ARC)
        .setIconSupplier(() -> DisposableToolPrintItems.iconStack());

    private DisposableToolPrintTypes() {}

    /** 在 GTCEu 的配方表注册窗口里登记本模组的表（幂等）。 */
    public static void init() {
        if (registered) {
            return;
        }
        registered = true;
        for (GTRecipeType type : INDEX.values()) {
            registerOne(type);
        }
    }

    public static void onRecipeTypeRegisterEvent(
        GTCEuAPI.RegisterEvent<ResourceLocation, GTRecipeType> event
    ) {
        init();
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(GTLModular.MOD_ID, path);
    }

    private static GTRecipeType type(
        String path, int itemIn, int itemOut, int fluidIn, int fluidOut
    ) {
        GTRecipeType type = new GTRecipeType(id(path), GROUP_MULTIBLOCK, new RecipeType<?>[0]);
        type.setEUIO(IO.IN);
        type.setMaxIOSize(itemIn, itemOut, fluidIn, fluidOut);
        type.setMaxTooltips(4);
        type.setXEIVisible(true);
        INDEX.put(type.registryName, type);
        return type;
    }

    private static void registerOne(GTRecipeType type) {
        GTRegistries.register(BuiltInRegistries.RECIPE_TYPE, type.registryName, type);
        GTRegistries.register(
            BuiltInRegistries.RECIPE_SERIALIZER, type.registryName, new GTRecipeSerializer()
        );
        GTRegistries.RECIPE_TYPES.register(type.registryName, type);
    }
}
