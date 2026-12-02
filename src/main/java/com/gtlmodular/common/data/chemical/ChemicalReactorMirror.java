package com.gtlmodular.common.data.chemical;

import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Content;
import com.gregtechceu.gtceu.api.recipe.lookup.GTRecipeLookup;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.registries.ForgeRegistries;

import com.gtlmodular.GTLModular;
import com.lowdragmc.lowdraglib.side.fluid.FluidStack;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class ChemicalReactorMirror {

    private static final String MIRROR_PATH_PREFIX = "lcr_mirror/";

    private static Field byTypeField;

    private static volatile boolean byTypeResolutionFailed;

    private ChemicalReactorMirror() {}

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(ChemicalReactorMirror::onServerStarted);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        try {
            install(event.getServer());
        } catch (Throwable t) {
            GTLModular.LOGGER.warn("[gtlmodular] 大型化学反应釜兼容镜像执行失败（已忽略，不影响启动）：{}", t.toString());
        }
    }

    /** 本轮真正干活的入口（幂等：重复调用按 id/产物去重）。 */
    public static synchronized void install(MinecraftServer server) {
        if (server == null) {
            return;
        }
        GTRecipeType source = GTRecipeTypes.CHEMICAL_RECIPES;
        GTRecipeType target = GTRecipeTypes.LARGE_CHEMICAL_RECIPES;

        RecipeManager manager = server.getRecipeManager();
        if (manager == null) {

            return;
        }
        Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> byType = readByType(manager);
        if (byType == null) {

            return;
        }

        Map<ResourceLocation, Recipe<?>> sources = byType.get(source);
        if (sources == null || sources.isEmpty()) {

            return;
        }

        Map<ResourceLocation, Recipe<?>> targetRecipes = byType.get(target);
        Map<ResourceLocation, Recipe<?>> merged = new LinkedHashMap<>();
        if (targetRecipes != null) {
            merged.putAll(targetRecipes);
        }
        Set<String> existingOutputs = new LinkedHashSet<>();
        for (Recipe<?> existing : merged.values()) {
            String key = outputKey(existing);
            if (key != null) {
                existingOutputs.add(key);
            }
        }

        GTRecipeLookup lookup = target.getLookup();
        int added = 0;
        int skipped = 0;
        int oversized = 0;
        int rejected = 0;
        int failed = 0;
        for (Map.Entry<ResourceLocation, Recipe<?>> entry : new ArrayList<>(sources.entrySet())) {
            Recipe<?> value = entry.getValue();
            if (!(value instanceof GTRecipe src)) {
                skipped++;
                continue;
            }
            String key = outputKey(src);
            if (key != null && existingOutputs.contains(key)) {
                skipped++;
                continue;
            }
            if (!fits(target, src)) {
                oversized++;
                continue;
            }
            try {
                GTRecipe mirror = copyTo(target, src, entry.getKey());
                if (mirror == null || mirror.getId() == null || merged.containsKey(mirror.getId())) {
                    skipped++;
                    continue;
                }
                if (lookup != null && !lookup.addRecipe(mirror)) {
                    rejected++;
                    continue;
                }
                merged.put(mirror.getId(), mirror);
                if (key != null) {
                    existingOutputs.add(key);
                }
                added++;
            } catch (Throwable t) {
                failed++;
                if (failed <= 5) {}
            }
        }

        if (added == 0) {

            return;
        }

        Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> next = new LinkedHashMap<>(byType);
        next.put(target, merged);
        if (!writeByType(manager, next)) {}
    }

    private static GTRecipe copyTo(GTRecipeType target, GTRecipe src, ResourceLocation sourceId) {
        GTRecipeBuilder builder = new GTRecipeBuilder(src, src.getType());
        GTRecipeBuilder copy = target.copyFrom(builder);
        String path = sourceId == null ? "unknown" : sourceId.toString().replace(':', '/');
        copy.id = new ResourceLocation(GTLModular.MOD_ID, MIRROR_PATH_PREFIX + path);
        return copy.buildRawRecipe();
    }

    /** 尺寸检查：超过目标表的 maxIOSize 就不镜像（否则 JEI 里会出现跑不了的配方）。 */
    private static boolean fits(GTRecipeType target, GTRecipe recipe) {
        return size(recipe.getInputContents(ItemRecipeCapability.CAP)) <=
            target.getMaxInputs(ItemRecipeCapability.CAP) &&
            size(recipe.getInputContents(FluidRecipeCapability.CAP)) <=
                target.getMaxInputs(FluidRecipeCapability.CAP) &&
            size(recipe.getOutputContents(ItemRecipeCapability.CAP)) <=
                target.getMaxOutputs(ItemRecipeCapability.CAP) &&
            size(recipe.getOutputContents(FluidRecipeCapability.CAP)) <=
                target.getMaxOutputs(FluidRecipeCapability.CAP);
    }

    private static int size(List<Content> list) {
        return list == null ? 0 : list.size();
    }

    private static String outputKey(Recipe<?> recipe) {
        if (!(recipe instanceof GTRecipe gt)) {
            return null;
        }
        TreeSet<String> parts = new TreeSet<>();
        List<Content> items = gt.getOutputContents(ItemRecipeCapability.CAP);
        if (items != null) {
            for (Content content : items) {
                Object value = content == null ? null : content.getContent();
                if (value instanceof ItemStack stack && !stack.isEmpty()) {
                    ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
                    if (id != null) {
                        parts.add("i:" + id);
                    }
                }
            }
        }
        List<Content> fluids = gt.getOutputContents(FluidRecipeCapability.CAP);
        if (fluids != null) {
            for (Content content : fluids) {
                Object value = content == null ? null : content.getContent();
                if (value instanceof FluidStack stack) {
                    ResourceLocation id = ForgeRegistries.FLUIDS.getKey(stack.getFluid());
                    if (id != null) {
                        parts.add("f:" + id);
                    }
                }
            }
        }
        return parts.isEmpty() ? null : String.join("|", parts);
    }

    @SuppressWarnings("unchecked")
    private static Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> readByType(
        RecipeManager manager
    ) {
        if (manager == null || byTypeResolutionFailed) {
            return null;
        }
        try {
            if (byTypeField == null) {
                for (String name : new String[] { "f_44007_", "recipes" }) {
                    try {
                        Field field = RecipeManager.class.getDeclaredField(name);
                        field.setAccessible(true);
                        byTypeField = field;
                        break;
                    } catch (NoSuchFieldException ignored) {}
                }
                if (byTypeField == null) {
                    byTypeResolutionFailed = true;
                    return null;
                }
            }
            return (Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>>) byTypeField.get(manager);
        } catch (Throwable t) {
            byTypeResolutionFailed = true;
            return null;
        }
    }

    private static boolean writeByType(
        RecipeManager manager, Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> map
    ) {
        try {
            if (byTypeField == null) {
                return false;
            }
            byTypeField.set(manager, map);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
