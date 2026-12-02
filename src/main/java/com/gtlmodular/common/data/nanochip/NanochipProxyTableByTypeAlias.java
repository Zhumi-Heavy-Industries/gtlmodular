package com.gtlmodular.common.data.nanochip;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.lookup.Branch;
import com.gregtechceu.gtceu.api.recipe.lookup.GTRecipeLookup;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.gtlmodular.GTLModular;
import com.gtlmodular.common.machine.MoltenPatternAssemblyPartMachine;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = GTLModular.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NanochipProxyTableByTypeAlias {

    private NanochipProxyTableByTypeAlias() {}

    private static final boolean ENABLED = false;

    private static final int CHECK_INTERVAL_TICKS = 5;

    private static final String[] BY_TYPE_FIELD_NAMES = { "f_44007_", "recipes" };

    private static final int TYPE_NOT_TRIED = -1;

    private static final int TYPE_UNKNOWN = -2;

    private static Field byTypeField;

    private static boolean resolutionFailed;

    private static Field slotTypeCacheField;

    private static boolean slotTypeCacheFieldFailed;

    private static boolean installedLogged;

    private static boolean refillLogged;

    private static boolean cacheClearLogged;

    private static boolean failureLogged;

    private static int tickCounter;

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (!ENABLED) {
            return;
        }
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        if (tickCounter++ % CHECK_INTERVAL_TICKS != 0) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (server == null) {
            return;
        }
        try {
            install(server.getRecipeManager());
        } catch (Throwable t) {
            if (!failureLogged) {
                failureLogged = true;
                GTLModular.LOGGER.warn(
                    "[gtlmodular] 主机表 byType 别名：安装过程异常（已忽略，不影响启动）：{}", t.toString()
                );
            }
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!ENABLED) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel)) {
            return;
        }
        if (!(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            // 本身不是 BlockEntity ⇒ 必须经 IMachineBlockEntity#getMetaMachine() 拿（javap 实证：
            if (
                blockEntity instanceof IMachineBlockEntity holder &&
                    holder.getMetaMachine() instanceof MoltenPatternAssemblyPartMachine machine
            ) {
                invalidateStaleTypeCache(machine);
            }
        }
    }

    /** ① 给主机表在 {@code byType} 里补只读别名键；幂等、自愈。 */
    private static void install(RecipeManager manager) throws IllegalAccessException {
        if (manager == null || resolutionFailed) {
            return;
        }
        GTRecipeType alias = NanochipRecipeTypes.ASSEMBLY_COMPLEX;
        if (alias == null) {
            return;
        }
        Field field = resolve(manager);
        if (field == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> byType = (Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>>) field
            .get(manager);
        if (byType == null) {
            return;
        }
        Map<ResourceLocation, Recipe<?>> parent = byType.get(GTRecipeTypes.CIRCUIT_ASSEMBLER_RECIPES);
        if (parent == null || parent.isEmpty()) {
            return;
        }
        if (!byType.containsKey(alias)) {
            Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> next = new LinkedHashMap<>(byType);
            next.put(alias, parent);
            field.set(manager, next);
            if (!installedLogged) {
                installedLogged = true;
            }
        }
        refillLookupIfEmpty(parent);
    }

    private static Field resolve(RecipeManager manager) {
        if (byTypeField != null) {
            return byTypeField;
        }
        if (resolutionFailed) {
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
                // 名字撞车保护：有值时必须是"键为 RecipeType"的那张表（byName 的键是 ResourceLocation）
                if (value instanceof Map<?, ?> map && !map.isEmpty() && !looksLikeByType(map)) {
                    continue;
                }
                byTypeField = candidate;
                return candidate;
            } catch (NoSuchFieldException ignored) {} catch (Throwable t) {
                if (!failureLogged) {
                    failureLogged = true;
                }
            }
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
        resolutionFailed = true;

        return null;
    }

    private static boolean looksLikeByType(Map<?, ?> map) {
        if (map.isEmpty()) {
            return false;
        }
        return map.keySet().iterator().next() instanceof RecipeType;
    }

    private static void invalidateStaleTypeCache(MoltenPatternAssemblyPartMachine machine) {
        try {
            Field field = resolveSlotTypeCacheField();
            if (field == null) {
                return;
            }
            int[] cache = (int[]) field.get(machine);
            if (cache == null) {
                return;
            }
            int cleared = 0;
            for (int i = 0; i < cache.length; i++) {
                if (cache[i] == TYPE_UNKNOWN) {
                    cache[i] = TYPE_NOT_TRIED;
                    cleared++;
                }
            }
            if (cleared > 0 && !cacheClearLogged) {
                cacheClearLogged = true;
            }
        } catch (Throwable t) {
            if (!failureLogged) {
                failureLogged = true;
            }
        }
    }

    private static Field resolveSlotTypeCacheField() {
        if (slotTypeCacheField != null) {
            return slotTypeCacheField;
        }
        if (slotTypeCacheFieldFailed) {
            return null;
        }
        try {
            Field candidate = MoltenPatternAssemblyPartMachine.class.getDeclaredField("slotRecipeType");
            if (candidate.getType() != int[].class) {
                slotTypeCacheFieldFailed = true;
                return null;
            }
            candidate.setAccessible(true);
            slotTypeCacheField = candidate;
            return candidate;
        } catch (Throwable t) {
            slotTypeCacheFieldFailed = true;

            return null;
        }
    }

    private static void refillLookupIfEmpty(Map<ResourceLocation, Recipe<?>> aliasRecipes) {
        GTRecipeType alias = NanochipRecipeTypes.ASSEMBLY_COMPLEX;
        if (alias == null) {
            return;
        }
        GTRecipeLookup lookup = alias.getLookup();
        if (lookup == null) {
            return;
        }
        Branch branch = lookup.getLookup();
        if (branch == null || !branch.isEmptyBranch()) {
            return;
        }
        int added = 0;
        for (Recipe<?> recipe : aliasRecipes.values()) {
            if (recipe instanceof GTRecipe gt && lookup.addRecipe(gt)) {
                added++;
            }
        }
        if (added > 0 && !refillLogged) {
            refillLogged = true;
        }
    }
}
