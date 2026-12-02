package com.gtlmodular.common.data.woodfactory;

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

public final class WoodFactoryRecipeTypes {

    private static final String GROUP_MULTIBLOCK = "multiblock";

    public static final ResourceLocation WOOD_DISTILLATION_ID = new ResourceLocation(
        GTLModular.MOD_ID, "wood_distillation"
    );

    private static final Map<ResourceLocation, GTRecipeType> INDEX = new LinkedHashMap<>();
    private static boolean registered;

    public static final GTRecipeType WOOD_DISTILLATION = type("wood_distillation", 2, 1, 1, 20)
        .setEUIO(IO.IN)
        .setProgressBar(
            GuiTextures.PROGRESS_BAR_ARROW,
            ProgressTexture.FillDirection.LEFT_TO_RIGHT
        )
        .setSound(GTSoundEntries.BATH);

    private WoodFactoryRecipeTypes() {}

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

    private static GTRecipeType type(
        String path, int itemIn, int itemOut, int fluidIn, int fluidOut
    ) {
        GTRecipeType type = new GTRecipeType(
            new ResourceLocation(GTLModular.MOD_ID, path),
            GROUP_MULTIBLOCK,
            new RecipeType<?>[0]
        );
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
