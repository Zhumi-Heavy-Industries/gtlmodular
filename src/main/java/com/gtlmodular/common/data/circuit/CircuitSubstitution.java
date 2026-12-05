package com.gtlmodular.common.data.circuit;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

import static com.gtlmodular.common.data.circuit.CircuitRecipeKeys.catalyst;
import static com.gtlmodular.common.data.circuit.CircuitRecipeKeys.entries;

final class CircuitSubstitution {

    private static final Pattern TOOL_SUFFIX = Pattern.compile("_(casting_mold|extruder_mold|field_shape|lens)$");
    private static final Pattern LASER_TAG = Pattern.compile("kubejs:laser_(\\d+)");
    private static final Pattern CIRCUIT_NBT = Pattern.compile("Configuration\\s*:\\s*(-?\\d+)");
    private static final String LENS_TAG = "forge:lenses/";
    private static final String WIREMILL = "gtceu:wiremill";
    private static final String EXTRUDER = "gtceu:extruder";

    private static final List<String> CASTING = List.of(
        "ingot", "plate", "gear", "small_gear", "credit", "bottle", "nugget",
        "ball", "cylinder", "block", "anvil", "name", "rotor", "pill"
    );
    private static final List<String> EXTRUDING = List.of(
        "plate", "rod", "ingot", "block", "gear", "small_gear", "ring", "bolt", "wire",
        "cell", "tiny_pipe", "small_pipe", "normal_pipe", "large_pipe", "huge_pipe",
        "bottle", "foil", "long_rod", "rotor"
    );
    private static final List<String> COLORS = List.of(
        "white", "black", "red", "green", "brown", "blue", "purple", "cyan",
        "light_gray", "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange"
    );

    record Recipe<T>(String id, String type, JsonObject json, T source, boolean added, boolean derived) {

        boolean legacy() {
            return id.startsWith("lens_module:") || id.startsWith("mold_module:");
        }

        int duration() {
            return json.has("duration") ? json.get("duration").getAsInt() : 0;
        }

        double eut() {
            double result = 0;
            for (JsonElement element : entries(json, "tickInputs", "eu")) {
                result += element.getAsJsonObject().get("content").getAsDouble();
            }
            return result;
        }

        Recipe<T> replacement(JsonObject replacement) {
            return new Recipe<>(id, type, replacement, null, true, derived);
        }
    }

    record Result<T>(Set<T> retired, List<Recipe<T>> replacements, int converted, int duplicates, int movedWires) {}

    private record Selector(String id, boolean tag) {}

    private record CircuitSlot(String type, int configuration) {}

    private record Reservation(String id, Set<CircuitRecipeKeys.Material> materials) {}

    private final Map<String, Integer> toolItems = new HashMap<>();
    private final Map<String, Integer> colors = new HashMap<>();
    private final Map<JsonElement, List<Selector>> selectors = new HashMap<>();
    private final Map<JsonElement, Integer> toolNumbers = new HashMap<>();
    private final CircuitRecipeKeys keys;

    CircuitSubstitution(
        Function<JsonElement, Set<String>> itemIds,
        Function<JsonElement, Set<String>> fluidIds,
        Function<String, Set<String>> itemTag
    ) {
        keys = new CircuitRecipeKeys(itemIds, fluidIds);
        registerMolds(CASTING, "_casting_mold");
        registerMolds(EXTRUDING, "_extruder_mold");
        toolItems.put("kubejs:ingot_field_shape", 1);
        toolItems.put("kubejs:ball_field_shape", 2);
        toolItems.put("kubejs:non_linear_optical_lens", 15);
        toolItems.put("gtladditions:spacetime_lens", 16);
        for (int i = 0; i < COLORS.size(); i++) {
            String color = COLORS.get(i);
            int number = 32 - i;
            colors.put(color, number);
            toolItems.put(i == 0 ? "gtceu:glass_lens" : "gtceu:" + color + "_glass_lens", number);
            for (String id : itemTag.apply(LENS_TAG + color)) {
                toolItems.put(id, number);
            }
        }
    }

    private void registerMolds(List<String> molds, String suffix) {
        for (int i = 0; i < molds.size(); i++) {
            toolItems.put("gtceu:" + molds.get(i) + suffix, i + 1);
        }
    }

    boolean affected(Recipe<?> recipe) {
        return recipe.legacy() || hasTools(recipe.json());
    }

    private boolean hasTools(JsonObject recipe) {
        for (JsonElement output : entries(recipe, "outputs", "item")) {
            if (
                atoms(output.getAsJsonObject().get("content")).stream()
                    .anyMatch(item -> !item.tag() && isTool(item.id()))
            ) {
                return false;
            }
        }
        for (JsonElement element : entries(recipe, "inputs", "item")) {
            JsonObject entry = element.getAsJsonObject();
            if (catalyst(entry) && toolNumber(entry.get("content")) != null) {
                return true;
            }
        }
        return false;
    }

    private boolean isTool(String id) {
        return toolItems.containsKey(id) || TOOL_SUFFIX.matcher(id).find();
    }

    private List<Selector> atoms(JsonElement value) {
        if (value == null) {
            return List.of();
        }
        return selectors.computeIfAbsent(value, root -> {
            List<Selector> result = new ArrayList<>();
            collectAtoms(root, result);
            return List.copyOf(result);
        });
    }

    private static void collectAtoms(JsonElement value, List<Selector> result) {
        if (value.isJsonArray()) {
            for (JsonElement child : value.getAsJsonArray()) {
                collectAtoms(child, result);
            }
        } else if (value.isJsonObject()) {
            JsonObject object = value.getAsJsonObject();
            if (object.has("ingredient")) {
                collectAtoms(object.get("ingredient"), result);
            } else if (object.has("item")) {
                result.add(new Selector(object.get("item").getAsString(), false));
            } else if (object.has("tag")) {
                result.add(new Selector(object.get("tag").getAsString(), true));
            } else if (object.has("items")) {
                collectAtoms(object.get("items"), result);
            } else if (object.has("children")) {
                collectAtoms(object.get("children"), result);
            }
        }
    }

    private Integer toolNumber(JsonElement ingredient) {
        int number = toolNumbers.computeIfAbsent(ingredient, key -> {
            int minimum = Integer.MAX_VALUE;
            for (Selector selector : atoms(key)) {
                Integer value = toolNumber(selector);
                if (value == null) {
                    return Integer.MAX_VALUE;
                }
                minimum = Math.min(minimum, value);
            }
            return minimum;
        });
        return number == Integer.MAX_VALUE ? null : number;
    }

    private Integer toolNumber(Selector selector) {
        String id = selector.id();
        if (selector.tag()) {
            if (id.startsWith(LENS_TAG)) {
                return colors.getOrDefault(id.substring(LENS_TAG.length()), 16);
            }
            if (id.equals("forge:lenses")) {
                return 32;
            }
            var laser = LASER_TAG.matcher(id);
            return laser.matches() ? 33 - Integer.parseInt(laser.group(1)) : null;
        }
        return isTool(id) ? toolItems.getOrDefault(id, 16) : null;
    }

    private static Integer circuitNumber(JsonElement ingredient) {
        if (ingredient == null || !ingredient.isJsonObject()) {
            return null;
        }
        JsonObject object = ingredient.getAsJsonObject();
        if (object.has("ingredient")) {
            return circuitNumber(object.get("ingredient"));
        }
        if (object.has("type") && object.get("type").getAsString().equals("gtceu:circuit")) {
            return object.get("configuration").getAsInt();
        }
        if (!object.has("item") || !object.get("item").getAsString().equals("gtceu:programmed_circuit")) {
            return null;
        }
        JsonElement nbt = object.get("nbt");
        if (nbt == null || nbt.isJsonNull()) {
            return null;
        }
        if (nbt.isJsonObject() && nbt.getAsJsonObject().has("Configuration")) {
            return nbt.getAsJsonObject().get("Configuration").getAsInt();
        }
        var match = CIRCUIT_NBT.matcher(nbt.isJsonPrimitive() ? nbt.getAsString() : nbt.toString());
        return match.find() ? Integer.parseInt(match.group(1)) : null;
    }

    private boolean isControl(JsonObject entry) {
        JsonElement ingredient = entry.get("content");
        return toolNumber(ingredient) != null || circuitNumber(ingredient) != null;
    }

    <T> Result<T> rewrite(List<Recipe<T>> recipes) {
        Set<T> retired = new LinkedHashSet<>();
        Map<String, Recipe<T>> byId = new LinkedHashMap<>();
        for (Recipe<T> recipe : recipes) {
            Recipe<T> shadowed = byId.put(recipe.id(), recipe);
            if (shadowed != null) {
                retire(retired, shadowed);
            }
        }

        Set<CircuitRecipeKeys.ItemFlow> rolledWire = new HashSet<>();
        for (Recipe<T> recipe : byId.values()) {
            if (recipe.type().equals(WIREMILL)) {
                rolledWire.add(keys.flow(recipe.json()));
            }
        }

        Map<CircuitRecipeKeys.Body, List<Recipe<T>>> groups = new LinkedHashMap<>();
        Map<String, Integer> movedCircuits = new HashMap<>();
        int movedWires = 0;
        for (Recipe<T> recipe : byId.values()) {
            List<Selector> wire = wireOutputs(recipe);
            if (!wire.isEmpty()) {
                retire(retired, recipe);
                if (rolledWire.contains(keys.flow(recipe.json()))) {
                    continue;
                }
                JsonObject json = recipe.json().deepCopy();
                json.addProperty("type", WIREMILL);
                String id = "circuit_tools:wiremill/" + recipe.id().replace(':', '/').replace('/', '_');
                movedCircuits.put(
                    id,
                    wire.stream().anyMatch(
                        item -> item.id().startsWith("fine_") || item.id().contains(":fine_") ||
                            item.id().endsWith("_fine_wire")
                    ) ? 3 : 1
                );
                recipe = new Recipe<>(id, WIREMILL, json, null, true, recipe.derived());
                movedWires++;
            }
            groups.computeIfAbsent(keys.body(recipe.type(), recipe.json()), ignored -> new ArrayList<>()).add(recipe);
        }

        Comparator<Recipe<T>> preference = Comparator.<Recipe<T>>comparingInt(recipe -> recipe.legacy() ? 0 : 1)
            .thenComparingInt(recipe -> recipe.legacy() && recipe.derived() ? 1 : 0)
            .thenComparingInt(Recipe::duration)
            .thenComparingDouble(Recipe::eut)
            .thenComparing(Recipe::id);
        Map<CircuitSlot, List<Reservation>> occupied = new HashMap<>();
        List<Recipe<T>> controlled = new ArrayList<>();
        List<Recipe<T>> replacements = new ArrayList<>();
        int duplicates = 0;
        for (List<Recipe<T>> group : groups.values()) {
            if (group.stream().noneMatch(recipe -> affected(recipe) || movedCircuits.containsKey(recipe.id()))) {
                for (Recipe<T> recipe : group) {
                    reserveUnchanged(occupied, recipe);
                    if (recipe.added() && recipe.source() == null) {
                        replacements.add(recipe);
                    }
                }
                continue;
            }
            Recipe<T> legacy = group.stream().filter(Recipe::legacy).min(preference).orElse(null);
            if (legacy != null) {
                controlled.add(legacy);
                for (Recipe<T> recipe : group) {
                    if (recipe != legacy) {
                        retire(retired, recipe);
                        duplicates++;
                    }
                }
            } else {
                Map<CircuitRecipeKeys.Semantics, Recipe<T>> unique = new LinkedHashMap<>();
                for (Recipe<T> recipe : group) {
                    CircuitRecipeKeys.Semantics key = keys.semantics(recipe.json(), this::isControl);
                    Recipe<T> previous = unique.putIfAbsent(key, recipe);
                    if (previous != null) {
                        if (preference.compare(recipe, previous) < 0) {
                            unique.put(key, recipe);
                            retire(retired, previous);
                        } else {
                            retire(retired, recipe);
                        }
                        duplicates++;
                    }
                }
                controlled.addAll(unique.values());
            }
        }

        controlled.sort(preference);
        int converted = 0;
        for (Recipe<T> recipe : controlled) {
            Integer preferred = movedCircuits.get(recipe.id());
            Integer circuit = null;
            Integer tool = null;
            for (JsonElement element : entries(recipe.json(), "inputs", "item")) {
                JsonObject entry = element.getAsJsonObject();
                if (!catalyst(entry)) {
                    continue;
                }
                if (circuit == null) {
                    circuit = circuitNumber(entry.get("content"));
                }
                if (tool == null) {
                    tool = toolNumber(entry.get("content"));
                }
            }
            if (circuit == null && tool == null) {
                if (recipe.added() && recipe.source() == null) {
                    replacements.add(recipe);
                }
                continue;
            }
            int config = preferred != null ? preferred : circuit != null ? circuit : tool;
            Set<CircuitRecipeKeys.Material> materials = keys.searchInputs(recipe.json(), this::isControl);
            if (collides(occupied, recipe, config, materials)) {
                config = 1;
                while (config <= 32 && collides(occupied, recipe, config, materials)) {
                    config++;
                }
                if (config > 32) {
                    throw new IllegalStateException("No free circuit configuration for " + recipe.id());
                }
            }
            reserve(occupied, recipe, config, materials);
            retire(retired, recipe);
            replacements.add(recipe.replacement(withCircuit(recipe.json(), config)));
            converted++;
        }
        return new Result<>(retired, replacements, converted, duplicates, movedWires);
    }

    private List<Selector> wireOutputs(Recipe<?> recipe) {
        if (!recipe.type().equals(EXTRUDER)) {
            return List.of();
        }
        List<Selector> result = new ArrayList<>();
        for (JsonElement element : entries(recipe.json(), "outputs", "item")) {
            List<Selector> output = atoms(element.getAsJsonObject().get("content"));
            if (
                output.stream().anyMatch(
                    item -> !item.tag() &&
                        (item.id().endsWith("_wire") || item.id().endsWith("_cable"))
                )
            ) {
                result.addAll(output);
            }
        }
        return result;
    }

    private void reserveUnchanged(Map<CircuitSlot, List<Reservation>> occupied, Recipe<?> recipe) {
        Set<CircuitRecipeKeys.Material> materials = null;
        for (JsonElement element : entries(recipe.json(), "inputs", "item")) {
            JsonObject entry = element.getAsJsonObject();
            Integer circuit = catalyst(entry) ? circuitNumber(entry.get("content")) : null;
            if (circuit != null) {
                if (materials == null) {
                    materials = keys.searchInputs(recipe.json(), this::isControl);
                }
                reserve(occupied, recipe, circuit, materials);
            }
        }
    }

    private static void reserve(
        Map<CircuitSlot, List<Reservation>> occupied, Recipe<?> recipe, int circuit,
        Set<CircuitRecipeKeys.Material> materials
    ) {
        occupied.computeIfAbsent(new CircuitSlot(recipe.type(), circuit), ignored -> new ArrayList<>())
            .add(new Reservation(recipe.id(), materials));
    }

    private static boolean collides(
        Map<CircuitSlot, List<Reservation>> occupied, Recipe<?> recipe, int circuit,
        Set<CircuitRecipeKeys.Material> materials
    ) {
        for (Reservation other : occupied.getOrDefault(new CircuitSlot(recipe.type(), circuit), List.of())) {
            if (
                !other.id().equals(recipe.id()) &&
                    (materials.containsAll(other.materials()) || other.materials().containsAll(materials))
            ) {
                return true;
            }
        }
        return false;
    }

    private JsonObject withCircuit(JsonObject recipe, int circuit) {
        JsonObject result = recipe.deepCopy();
        JsonArray item = result.getAsJsonObject("inputs").getAsJsonArray("item");
        JsonArray retained = new JsonArray();
        for (JsonElement element : item) {
            JsonObject entry = element.getAsJsonObject();
            if (!catalyst(entry) || !isControl(entry)) {
                retained.add(entry);
            }
        }
        JsonObject ingredient = new JsonObject();
        ingredient.addProperty("type", "gtceu:circuit");
        ingredient.addProperty("configuration", circuit);
        JsonObject sized = new JsonObject();
        sized.addProperty("type", "gtceu:sized");
        sized.addProperty("count", 1);
        sized.add("ingredient", ingredient);
        JsonObject control = new JsonObject();
        control.add("content", sized);
        control.addProperty("chance", 0);
        control.addProperty("maxChance", 10000);
        control.addProperty("tierChanceBoost", 0);
        retained.add(control);
        result.getAsJsonObject("inputs").add("item", retained);
        return result;
    }

    private static <T> void retire(Set<T> retired, Recipe<T> recipe) {
        if (recipe.source() != null) {
            retired.add(recipe.source());
        }
    }
}
