package com.gtlmodular.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.stream.Stream;

import static com.gtlmodular.datagen.ModDataGenerator.array;
import static com.gtlmodular.datagen.ModDataGenerator.object;
import static com.gtlmodular.datagen.ModDataGenerator.tokens;

final class RecipeData {

    private RecipeData() {}

    static JsonObject machine(String[] row) {
        var recipe = object(
            "type", row[1],
            "duration", Integer.parseInt(row[2]),
            "tickInputs",
            object("eu", array(object("content", Long.parseLong(row[3])))),
            "inputs", io(row[5], row[6]),
            "outputs", io(row[7], row[8])
        );
        appendConditions(recipe, row[4]);
        if (!row[9].isEmpty()) {
            var data = new JsonObject();
            for (String field : tokens(row[9])) {
                String[] pair = field.split("=", 2);
                if (pair[1].startsWith("%")) data.addProperty(pair[0], pair[1].substring(1));
                else data.addProperty(pair[0], Long.parseLong(pair[1]));
            }
            recipe.add("data", data);
        }
        if (!row[10].isEmpty()) recipe.addProperty("blastFurnaceTemp", Integer.parseInt(row[10]));
        if (!row[11].isEmpty()) {
            recipe.add(
                "recipeConditions",
                array(object("type", "gtceu:cleanroom", "cleanroom", row[11]))
            );
        }
        return recipe;
    }

    static JsonObject crafting(String[] row) {
        var recipe = object("type", "minecraft:" + row[1]);
        appendConditions(recipe, row[2]);
        String[] result = row[3].split("\\*", 2);
        var resultObject = object("item", result[0]);
        if (result.length == 2) resultObject.addProperty("count", Integer.parseInt(result[1]));
        recipe.add("result", resultObject);
        if (!row[4].isEmpty()) recipe.addProperty("category", row[4]);
        if (row[1].equals("crafting_shaped")) {
            var pattern = new JsonArray();
            Stream.of(row[5].split("/", -1)).forEach(pattern::add);
            var keys = new JsonObject();
            for (String key : tokens(row[6])) {
                String[] pair = key.split("=", 2);
                keys.add(pair[0], ingredient(pair[1]));
            }
            recipe.add("pattern", pattern);
            recipe.add("key", keys);
        } else {
            var ingredients = new JsonArray();
            tokens(row[7]).forEach(id -> ingredients.add(ingredient(id)));
            recipe.add("ingredients", ingredients);
        }
        return recipe;
    }

    private static void appendConditions(JsonObject recipe, String spec) {
        if (spec.isEmpty()) return;
        var conditions = new JsonArray();
        for (String mod : tokens(spec)) {
            boolean inverted = mod.startsWith("!");
            var loaded = object("type", "forge:mod_loaded", "modid", inverted ? mod.substring(1) : mod);
            conditions.add(inverted ? object("type", "forge:not", "value", loaded) : loaded);
        }
        recipe.add("conditions", conditions);
    }

    private static JsonObject io(String items, String fluids) {
        var contents = new JsonObject();
        if (!items.isEmpty()) {
            var entries = new JsonArray();
            tokens(items).forEach(spec -> entries.add(item(spec)));
            contents.add("item", entries);
        }
        if (!fluids.isEmpty()) {
            var entries = new JsonArray();
            for (String spec : tokens(fluids)) {
                var fluid = spec.split("\\*", 2);
                entries.add(
                    object(
                        "content",
                        object(
                            "amount",
                            Long.parseLong(fluid[1]),
                            "value",
                            object("fluid", fluid[0])
                        )
                    )
                );
            }
            contents.add("fluid", entries);
        }
        return contents;
    }

    private static JsonObject item(String spec) {
        String[] halves = spec.split("@", 2);
        String item = halves[0];
        JsonObject value;
        if (item.startsWith("circuit=")) {
            value = object(
                "type",
                "gtceu:circuit",
                "configuration",
                Integer.parseInt(item.substring("circuit=".length()))
            );
        } else {
            String[] parts = item.split("\\*", 2);
            value = ingredient(parts[0]);
            if (parts.length == 2) {
                value = object(
                    "type",
                    "gtceu:sized",
                    "count",
                    Long.parseLong(parts[1]),
                    "ingredient",
                    value
                );
            }
        }
        var content = object("content", value);
        if (halves.length == 2) {
            String[] chance = halves[1].split("/");
            content.addProperty("chance", Integer.parseInt(chance[0]));
            if (chance.length == 3) {
                content.addProperty("maxChance", Integer.parseInt(chance[1]));
                content.addProperty("tierChanceBoost", Integer.parseInt(chance[2]));
            }
        }
        return content;
    }

    private static JsonObject ingredient(String id) {
        return id.startsWith("#") ? object("tag", id.substring(1)) : object("item", id);
    }
}
