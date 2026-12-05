package com.gtlmodular.common.data.circuit;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

final class CircuitRecipeKeys {

    private static final Pattern EXACT_INGREDIENT = Pattern.compile("\"(?:nbt|configuration|data)\"");
    private static final JsonObject EMPTY_OBJECT = new JsonObject();
    private static final JsonArray EMPTY_ARRAY = new JsonArray();

    private final Function<JsonElement, Set<String>> itemIds;
    private final Function<JsonElement, Set<String>> fluidIds;
    private final Map<JsonElement, JsonElement> itemSelectors = new HashMap<>();
    private final Map<JsonElement, JsonElement> fluidSelectors = new HashMap<>();

    CircuitRecipeKeys(Function<JsonElement, Set<String>> itemIds, Function<JsonElement, Set<String>> fluidIds) {
        this.itemIds = itemIds;
        this.fluidIds = fluidIds;
    }

    record ItemFlow(Map<String, Map<JsonObject, Integer>> inputs, Map<String, Map<JsonObject, Integer>> outputs) {}

    record Body(String type, ItemFlow flow, Map<String, Map<JsonObject, Integer>> tickOutputs) {}

    record Semantics(
        Map<String, Map<JsonObject, Integer>> catalysts,
        Map<String, Map<JsonObject, Integer>> tickInputs,
        JsonElement conditions,
        JsonObject data,
        JsonElement inputChance,
        JsonElement outputChance,
        JsonElement tickInputChance,
        JsonElement tickOutputChance
    ) {}

    record Material(String capability, JsonElement selector) {}

    ItemFlow flow(JsonObject recipe) {
        return new ItemFlow(
            contents(recipe, "inputs", (capability, entry) -> !catalyst(entry), false),
            contents(recipe, "outputs", (capability, entry) -> true, false)
        );
    }

    Body body(String type, JsonObject recipe) {
        return new Body(type, flow(recipe), contents(recipe, "tickOutputs", (capability, entry) -> true, false));
    }

    Semantics semantics(JsonObject recipe, Predicate<JsonObject> isControl) {
        JsonObject data = object(recipe, "data").deepCopy();
        data.remove("euTier");
        return new Semantics(
            contents(
                recipe, "inputs",
                (capability, entry) -> catalyst(entry) && (!capability.equals("item") || !isControl.test(entry)), false
            ),
            contents(recipe, "tickInputs", (capability, entry) -> true, true),
            array(recipe, "recipeConditions"),
            data,
            object(recipe, "inputChanceLogics"),
            object(recipe, "outputChanceLogics"),
            object(recipe, "tickInputChanceLogics"),
            object(recipe, "tickOutputChanceLogics")
        );
    }

    Set<Material> searchInputs(JsonObject recipe, Predicate<JsonObject> isControl) {
        Set<Material> keys = new HashSet<>();
        for (String capability : List.of("item", "fluid")) {
            for (JsonElement element : entries(recipe, "inputs", capability)) {
                JsonObject entry = element.getAsJsonObject();
                if (!capability.equals("item") || !catalyst(entry) || !isControl.test(entry)) {
                    JsonElement content = entry.get("content");
                    JsonElement selector = capability.equals("item") ? itemSelector(content) : fluidSelector(content);
                    keys.add(new Material(capability, selector));
                }
            }
        }
        return keys;
    }

    private Map<String, Map<JsonObject, Integer>> contents(
        JsonObject recipe, String section, BiPredicate<String, JsonObject> include, boolean omitEu
    ) {
        Map<String, Map<JsonObject, Integer>> result = new HashMap<>();
        for (var capability : object(recipe, section).entrySet()) {
            String name = capability.getKey();
            if (omitEu && name.equals("eu")) {
                continue;
            }
            for (JsonElement element : capability.getValue().getAsJsonArray()) {
                JsonObject entry = element.getAsJsonObject();
                if (!include.test(name, entry)) {
                    continue;
                }
                JsonObject key = new JsonObject();
                entry.entrySet().forEach(field -> key.add(field.getKey(), field.getValue()));
                defaultValue(key, "chance", 10000);
                defaultValue(key, "maxChance", 10000);
                defaultValue(key, "tierChanceBoost", 0);
                JsonElement content = entry.get("content");
                if (content != null && (content.isJsonObject() || content.isJsonArray())) {
                    if (name.equals("item")) {
                        JsonObject normalized = new JsonObject();
                        normalized.add("count", valueOr(object(content), "count", new JsonPrimitive(1)));
                        normalized.add("ingredient", itemSelector(content));
                        key.add("content", normalized);
                    } else if (name.equals("fluid") && object(content).has("value")) {
                        JsonObject fluid = content.getAsJsonObject();
                        JsonObject normalized = new JsonObject();
                        if (fluid.has("amount")) {
                            normalized.add("amount", fluid.get("amount"));
                        }
                        normalized.add("value", fluidSelector(content));
                        if (fluid.has("nbt")) {
                            normalized.add("nbt", fluid.get("nbt"));
                        }
                        key.add("content", normalized);
                    }
                }
                result.computeIfAbsent(name, ignored -> new HashMap<>()).merge(key, 1, Integer::sum);
            }
        }
        return result;
    }

    private JsonElement itemSelector(JsonElement content) {
        if (content == null || !(content.isJsonObject() || content.isJsonArray())) {
            return JsonNull.INSTANCE;
        }
        JsonElement inner = valueOr(object(content), "ingredient", content);
        return itemSelectors.computeIfAbsent(
            inner,
            value -> EXACT_INGREDIENT.matcher(value.toString()).find() ? value :
                normalizedIds(value, itemIds.apply(value))
        );
    }

    private JsonElement fluidSelector(JsonElement content) {
        if (content == null || !content.isJsonObject() || !content.getAsJsonObject().has("value")) {
            return JsonNull.INSTANCE;
        }
        JsonElement selector = content.getAsJsonObject().get("value");
        return fluidSelectors.computeIfAbsent(selector, value -> normalizedIds(value, fluidIds.apply(value)));
    }

    private static JsonElement normalizedIds(JsonElement original, Set<String> ids) {
        if (ids.isEmpty()) {
            return original;
        }
        JsonArray result = new JsonArray();
        new TreeSet<>(ids).forEach(result::add);
        return result;
    }

    private static void defaultValue(JsonObject object, String key, int fallback) {
        if (!object.has(key)) {
            object.addProperty(key, fallback);
        }
    }

    private static JsonElement valueOr(JsonObject object, String key, JsonElement fallback) {
        return object.has(key) ? object.get(key) : fallback;
    }

    private static JsonObject object(JsonElement element) {
        return element.isJsonObject() ? element.getAsJsonObject() : EMPTY_OBJECT;
    }

    static JsonObject object(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonObject() ? object.getAsJsonObject(key) : EMPTY_OBJECT;
    }

    static JsonArray array(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonArray() ? object.getAsJsonArray(key) : EMPTY_ARRAY;
    }

    static JsonArray entries(JsonObject recipe, String section, String capability) {
        return array(object(recipe, section), capability);
    }

    static boolean catalyst(JsonObject entry) {
        return entry.has("chance") && entry.get("chance").getAsInt() == 0;
    }
}
