package com.gtlmodular.common.data.circuit;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeSerializer;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.data.recipe.builder.GTRecipeBuilder;
import com.gregtechceu.gtceu.integration.kjs.recipe.GTRecipeSchema.GTRecipeJS;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fml.loading.FMLPaths;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.gtlmodular.GTLModular;
import com.gtlmodular.common.config.GTLModularConfig;
import dev.latvian.mods.kubejs.core.IngredientKJS;
import dev.latvian.mods.kubejs.item.ingredient.IngredientJS;
import dev.latvian.mods.kubejs.item.ingredient.TagContext;
import dev.latvian.mods.kubejs.recipe.JsonRecipeJS;
import dev.latvian.mods.kubejs.recipe.RecipeJS;
import dev.latvian.mods.kubejs.recipe.RecipesEventJS;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

public final class KjsCircuitSubstitution {

    private static final Gson GSON = new Gson();
    private static final Set<RecipesEventJS> COMPLETED = Collections.newSetFromMap(new WeakHashMap<>());

    private KjsCircuitSubstitution() {}

    public static void apply(RecipesEventJS event) {
        if (
            !GTLModularConfig.useJavaCircuitSubstitution() ||
                Files.exists(FMLPaths.GAMEDIR.get().resolve("kubejs/server_scripts/circuit_substitution.js"))
        ) {
            return;
        }
        synchronized (COMPLETED) {
            if (!COMPLETED.contains(event)) {
                rewrite(event);
                COMPLETED.add(event);
            }
        }
    }

    private static void rewrite(RecipesEventJS event) {
        long started = System.nanoTime();
        var rewrite = new CircuitSubstitution(
            json -> ((IngredientKJS) IngredientJS.of(GSON.fromJson(json, Object.class))).kjs$getItemIds(),
            KjsCircuitSubstitution::fluidIds,
            tag -> ((IngredientKJS) IngredientJS.of("#" + tag)).kjs$getItemIds()
        );
        List<CircuitSubstitution.Recipe<RecipeJS>> originals = collect(event.originalRecipes.values(), false);
        List<CircuitSubstitution.Recipe<RecipeJS>> added = collect(event.addedRecipes, true);
        Set<RecipeJS> retired = new LinkedHashSet<>();
        Set<String> expandTypes = new HashSet<>();
        expandTypes.add("gtceu:vacuum_freezer");
        for (var recipe : added) {
            if (rewrite.affected(recipe)) {
                expandTypes.add(recipe.type());
            }
        }

        List<CircuitSubstitution.Recipe<RecipeJS>> candidates = new ArrayList<>(originals.size() + added.size());
        candidates.addAll(originals);
        int derived = 0;
        for (var recipe : added) {
            if (recipe.source() instanceof GTRecipeJS source && expandTypes.contains(recipe.type())) {
                derived += expand(recipe, source, candidates);
                retired.add(source);
            } else {
                candidates.add(recipe);
            }
        }

        var result = rewrite.rewrite(candidates);
        List<RecipeJS> replacements = new ArrayList<>(result.replacements().size());
        for (var replacement : result.replacements()) {
            var recipe = new JsonRecipeJS();
            recipe.type = event.getRecipeFunction(replacement.type());
            recipe.json = replacement.json().deepCopy();
            recipe.json.addProperty("type", replacement.type());
            recipe.originalJson = recipe.json;
            recipe.newRecipe = true;
            recipe.changed = true;
            recipe.initValues(false);
            recipe.id = ResourceLocation.tryParse(replacement.id());
            replacements.add(recipe);
        }

        retired.addAll(result.retired());
        for (RecipeJS recipe : retired) {
            recipe.remove();
            // GTCEu can still rebuild a removed GTRecipeJS marked as new.
            recipe.newRecipe = false;
        }
        for (RecipeJS recipe : replacements) {
            event.addRecipe(recipe, true);
        }
        GTLModular.LOGGER.info(
            "Tool circuits finalized in {} ms ({} scanned, {} converted, {} duplicates, {} wire recipes moved, {} derived)",
            (System.nanoTime() - started) / 1_000_000, originals.size() + added.size(), result.converted(),
            result.duplicates(), result.movedWires(), derived
        );
    }

    private static List<CircuitSubstitution.Recipe<RecipeJS>> collect(Iterable<RecipeJS> recipes, boolean added) {
        List<CircuitSubstitution.Recipe<RecipeJS>> result = new ArrayList<>();
        for (RecipeJS recipe : recipes) {
            if (recipe.removed) {
                continue;
            }
            ResourceLocation type = recipe.getType();
            RecipeType<?> registered = BuiltInRegistries.RECIPE_TYPE.get(type);
            if (registered instanceof GTRecipeType) {
                recipe.serialize();
                result.add(
                    new CircuitSubstitution.Recipe<>(
                        recipe.getId(), type.toString(), recipe.json, recipe, added, false
                    )
                );
            }
        }
        return result;
    }

    private static int expand(
        CircuitSubstitution.Recipe<RecipeJS> record,
        GTRecipeJS source,
        List<CircuitSubstitution.Recipe<RecipeJS>> candidates
    ) {
        JsonObject nativeJson = record.json().deepCopy();
        nativeJson.addProperty("type", record.type());
        if (nativeJson.has("recipeConditions")) {
            JsonArray conditions = new JsonArray();
            for (JsonElement element : nativeJson.getAsJsonArray("recipeConditions")) {
                JsonObject condition = element.getAsJsonObject();
                JsonObject data = condition.has("data") ? condition.getAsJsonObject("data") : condition;
                JsonObject unwrapped = data.deepCopy();
                unwrapped.add("type", condition.get("type"));
                conditions.add(unwrapped);
            }
            nativeJson.add("recipeConditions", conditions);
        }
        GTRecipe recipe = GTRecipeSerializer.SERIALIZER.fromJson(ResourceLocation.tryParse(record.id()), nativeJson);
        GTRecipeBuilder builder = recipe.recipeType.recipeBuilder(source.idWithoutType());
        builder.duration = recipe.duration;
        builder.data = recipe.data.copy();
        builder.isFuel = recipe.isFuel();
        builder.input.putAll(recipe.inputs);
        builder.output.putAll(recipe.outputs);
        builder.tickInput.putAll(recipe.tickInputs);
        builder.tickOutput.putAll(recipe.tickOutputs);
        builder.inputChanceLogic.putAll(recipe.inputChanceLogics);
        builder.outputChanceLogic.putAll(recipe.outputChanceLogics);
        builder.tickInputChanceLogic.putAll(recipe.tickInputChanceLogics);
        builder.tickOutputChanceLogic.putAll(recipe.tickOutputChanceLogics);
        builder.conditions.addAll(recipe.conditions);
        builder.researchRecipeEntries().addAll(source.researchRecipeEntries());

        int start = candidates.size();
        builder.save(finished -> {
            String id = finished.getId().toString();
            JsonObject json = finished.serializeRecipe();
            candidates.add(
                new CircuitSubstitution.Recipe<>(
                    id, json.get("type").getAsString(), json, null, true, !id.equals(record.id())
                )
            );
        });
        int derived = 0;
        for (int i = start; i < candidates.size(); i++) {
            if (candidates.get(i).derived()) {
                derived++;
            }
        }
        return derived;
    }

    private static Set<String> fluidIds(JsonElement selector) {
        JsonObject json = new JsonObject();
        json.addProperty("amount", 1);
        json.add("value", selector);
        FluidIngredient ingredient = FluidIngredient.fromJson(json);
        Set<String> result = new HashSet<>();
        for (FluidIngredient.Value value : ingredient.values) {
            if (value instanceof FluidIngredient.TagValue tag) {
                // Native registry tags are bound after this reload stage.
                for (Holder<Fluid> holder : TagContext.INSTANCE.getValue().getTag(tag.getTag())) {
                    result.add(BuiltInRegistries.FLUID.getKey(holder.value()).toString());
                }
            } else {
                result.add(value.serialize().get("fluid").getAsString());
            }
        }
        return result;
    }
}
