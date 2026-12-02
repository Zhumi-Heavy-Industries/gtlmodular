package com.gtlmodular.common.data.module;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.lookup.GTRecipeLookup;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.IEventBus;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SpaceOreRecipeMirror {

    private SpaceOreRecipeMirror() {}

    public static final ResourceLocation BASE_TYPE_ID = new ResourceLocation("gtceu", "steam_space_ore_processor");

    public static final ResourceLocation FALLBACK_TYPE_ID = new ResourceLocation("gtceu", "integrated_ore_processor");

    public static final ResourceLocation TARGET_TYPE_ID = new ResourceLocation("gtceu", "space_ore_processor");

    public static final long MIRROR_EUT = GTValues.VA[GTValues.HV];

    private static final String[] BY_TYPE_FIELD_NAMES = { "f_44007_", "recipes" };

    private static final Object LOCK = new Object();

    /** 本轮是否已经处理过（幂等：同一 JVM 只处理第一次 ServerStarted）。 */
    private static volatile boolean handled;

    /** 处理失败过（不再重试，避免每次进世界都炸一次）。 */
    private static volatile boolean handleFailed;

    private static volatile boolean skipLogged;

    private static volatile boolean resultLogged;

    private static Field byTypeField;

    private static volatile boolean byTypeResolutionFailed;

    public static void register(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.addListener(SpaceOreRecipeMirror::onServerStarted);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        if (handled || handleFailed) {
            return;
        }
        if (!GTLModularConfig.isSpaceOreRecipeMirrorEnabled()) {
            logSkipOnce("配置 spaceOre.recipeMirror=false");
            return;
        }
        synchronized (LOCK) {
            if (handled || handleFailed) {
                return;
            }
            try {
                mirrorNow(event.getServer());
                handled = true;
            } catch (Throwable t) {
                handleFailed = true;
                GTLModular.LOGGER.warn("[gtlmodular] 天基矿石处理厂配方镜像执行失败（已忽略，不影响游戏）：{}", t.toString());
            }
        }
    }

    private static void mirrorNow(MinecraftServer server) {
        if (server == null) {
            logSkipOnce("拿不到服务器实例");
            return;
        }
        GTRecipeType target = GTRegistries.RECIPE_TYPES.get(TARGET_TYPE_ID);
        if (target == null) {
            logSkipOnce("目标配方表未注册（target=" + TARGET_TYPE_ID + "）");
            return;
        }
        RecipeManager manager = server.getRecipeManager();
        if (manager == null) {
            logSkipOnce("拿不到配方管理器");
            return;
        }
        Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> byType = readByType(manager);
        if (byType == null) {
            logSkipOnce("拿不到 RecipeManager 的 byType 索引");
            return;
        }

        Map<ResourceLocation, Recipe<?>> existing = byType.get(target);
        int existingCount = existing == null ? 0 : existing.size();
        if (existingCount > 0) {
            logSkipOnce(
                "目标配方表 " + TARGET_TYPE_ID + " 已有 " + existingCount + " 条配方 ⇒ 本轮不镜像（幂等，一条都不加、一条都不清）"
            );
            return;
        }

        GTRecipeType source = GTRegistries.RECIPE_TYPES.get(BASE_TYPE_ID);
        List<GTRecipe> sources = source == null ? List.of() : collect(manager, source);
        if (sources.isEmpty()) {
            GTRecipeType fallback = GTRegistries.RECIPE_TYPES.get(FALLBACK_TYPE_ID);
            if (fallback != null) {
                List<GTRecipe> alt = collect(manager, fallback);
                if (!alt.isEmpty()) {
                    source = fallback;
                    sources = alt;
                }
            }
        }
        if (source == null || sources.isEmpty()) {
            logSkipOnce("源配方表一条配方都没有（" + BASE_TYPE_ID + " / " + FALLBACK_TYPE_ID + "）");
            return;
        }

        int failed = 0;
        List<GTRecipe> copies = new ObjectArrayList<>();
        for (GTRecipe src : sources) {
            try {
                copies.add(copyOne(target, src));
            } catch (Throwable t) {
                failed++;
                if (failed <= 5) {}
            }
        }
        if (copies.isEmpty()) {
            GTLModular.LOGGER.warn(
                "[gtlmodular] 天基矿石处理厂配方镜像结果：源 {} {} 条 → 目标 {} 0 条，失败 {} 条。",
                source.registryName,
                sources.size(),
                TARGET_TYPE_ID,
                failed
            );
            return;
        }

        GTRecipeLookup lookup = target.getLookup();
        int addedToLookup = 0;
        if (lookup != null) {
            // 目标表本轮按幂等闸是空的；先清一次是为了扛住「byType 空但 lookup 非空」的异常残留，
            lookup.removeAllRecipes();
            for (GTRecipe copy : copies) {
                if (lookup.addRecipe(copy)) {
                    addedToLookup++;
                }
            }
        }

        Map<ResourceLocation, Recipe<?>> fresh = new LinkedHashMap<>();
        for (GTRecipe copy : copies) {
            ResourceLocation id = copy.getId();
            if (id == null || fresh.containsKey(id)) {
                id = new ResourceLocation(
                    TARGET_TYPE_ID.getNamespace(),
                    TARGET_TYPE_ID.getPath() + "/mirrored_" + fresh.size()
                );
            }
            fresh.put(id, copy);
        }
        Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> next = new LinkedHashMap<>(byType);
        next.put(target, fresh);
        writeByType(manager, next);

        resultLogged = true;
    }

    private static GTRecipe copyOne(GTRecipeType target, GTRecipe src) {
        GTRecipeBuilder srcBuilder = new GTRecipeBuilder(src, src.getType());
        GTRecipeBuilder copy = target.copyFrom(srcBuilder);
        clearEuInput(copy);
        copy.EUt(MIRROR_EUT);
        clearFluidInputs(copy);
        return copy.buildRawRecipe();
    }

    private static List<GTRecipe> collect(RecipeManager manager, GTRecipeType type) {
        List<GTRecipe> out = new ObjectArrayList<>();
        Set<ResourceLocation> seen = new LinkedHashSet<>();
        for (Recipe<?> recipe : manager.getRecipes()) {
            if (recipe.getType() != type || !(recipe instanceof GTRecipe gt)) {
                continue;
            }
            ResourceLocation id = gt.getId();
            if (id != null && !seen.add(id)) {
                continue;
            }
            out.add(gt);
        }
        return out;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static void clearEuInput(GTRecipeBuilder copy) {
        Map inputs = copy.input;
        Map tickInputs = copy.tickInput;
        inputs.remove(EURecipeCapability.CAP);
        tickInputs.remove(EURecipeCapability.CAP);
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static void clearFluidInputs(GTRecipeBuilder copy) {
        Map inputs = copy.input;
        if (inputs.get(FluidRecipeCapability.CAP) != null) {
            inputs.put(FluidRecipeCapability.CAP, new ObjectArrayList<>());
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> readByType(
        RecipeManager manager
    ) {
        Field field = resolveByTypeField(manager);
        if (field == null) {
            return null;
        }
        try {
            Object value = field.get(manager);
            return value instanceof Map<?, ?> map ? (Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>>) map : null;
        } catch (Throwable t) {

            return null;
        }
    }

    private static void writeByType(
        RecipeManager manager, Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> next
    ) {
        Field field = resolveByTypeField(manager);
        if (field == null) {
            return;
        }
        try {
            field.set(manager, next);
        } catch (Throwable t) {

        }
    }

    private static Field resolveByTypeField(RecipeManager manager) {
        if (byTypeField != null) {
            return byTypeField;
        }
        if (byTypeResolutionFailed) {
            return null;
        }
        for (String name : BY_TYPE_FIELD_NAMES) {
            try {
                Field candidate = RecipeManager.class.getDeclaredField(name);
                if (!Map.class.isAssignableFrom(candidate.getType())) {
                    continue;
                }
                candidate.setAccessible(true);
                Object value = candidate.get(manager);
                // 名字撞车保护：有值时必须是「键为 RecipeType」的那张表（byName 的键是 ResourceLocation）
                if (value instanceof Map<?, ?> map && !map.isEmpty() && !looksLikeByType(map)) {
                    continue;
                }
                byTypeField = candidate;
                return candidate;
            } catch (NoSuchFieldException ignored) {} catch (Throwable ignored) {}
        }
        for (Field candidate : RecipeManager.class.getDeclaredFields()) {
            if (!Map.class.isAssignableFrom(candidate.getType())) {
                continue;
            }
            try {
                candidate.setAccessible(true);
                if (candidate.get(manager) instanceof Map<?, ?> map && looksLikeByType(map)) {
                    byTypeField = candidate;
                    return candidate;
                }
            } catch (Throwable ignored) {}
        }
        byTypeResolutionFailed = true;

        return null;
    }

    private static boolean looksLikeByType(Map<?, ?> map) {
        return !map.isEmpty() && map.keySet().iterator().next() instanceof RecipeType;
    }

    private static void logSkipOnce(String why) {
        if (skipLogged) {
            return;
        }
        skipLogged = true;
    }

    public static boolean isHandled() {
        return handled;
    }

    public static boolean isResultLogged() {
        return resultLogged;
    }
}
