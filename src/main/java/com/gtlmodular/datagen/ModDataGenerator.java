package com.gtlmodular.datagen;

import net.minecraft.SharedConstants;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraftforge.client.model.generators.BlockModelBuilder;
import net.minecraftforge.client.model.generators.ItemModelBuilder;
import net.minecraftforge.client.model.generators.ModelBuilder;
import net.minecraftforge.client.model.generators.ModelFile;
import net.minecraftforge.common.data.ExistingFileHelper;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.gtlmodular.common.data.NeoEcoDustTagPack;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class ModDataGenerator implements DataProvider {

    private static final String ASSETS = "assets/gtlmodular/";
    private static final String DATA = "data/gtlmodular/";

    private final Path output;

    public ModDataGenerator(Path output) {
        this.output = output;
    }

    public static void main(String[] args) {
        if (args.length != 1)
            throw new IllegalArgumentException("Usage: ModDataGenerator <output>");
        SharedConstants.tryDetectVersion();
        new ModDataGenerator(Path.of(args[0])).run(CachedOutput.NO_CACHE).join();
    }

    @Override
    public String getName() {
        return "GTL Modular resource and data packs";
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        Map<String, JsonObject> resources = new LinkedHashMap<>();
        generateModels(resources);
        rows("blocks.tsv", 2, row -> generateBlock(resources, row));
        rows(
            "machine-recipes.tsv",
            12,
            row -> resources.put(DATA + "recipes/" + row[0], RecipeData.machine(row))
        );
        rows(
            "crafting-recipes.tsv",
            8,
            row -> resources.put(DATA + "recipes/" + row[0], RecipeData.crafting(row))
        );
        var eggs = new JsonArray();
        rows(
            "spawn-eggs.tsv",
            2,
            row -> eggs.add(
                row[1].equals("required") ? new JsonPrimitive(row[0]) : object("id", row[0], "required", false)
            )
        );
        resources.put(DATA + "tags/items/spawn_eggs", object("replace", false, "values", eggs));
        generateNeoEcoDustTags(resources);
        var writes = new ArrayList<CompletableFuture<?>>(resources.size() + 1);
        writes.add(
            DataProvider.saveStable(
                cache,
                object(
                    "pack",
                    object(
                        "description",
                        "GTL Modular NeoEcoAE dust tags",
                        "pack_format",
                        SharedConstants.getCurrentVersion()
                            .getPackVersion(PackType.SERVER_DATA)
                    )
                ),
                output.resolve(NeoEcoDustTagPack.DIRECTORY + "/pack.mcmeta")
            )
        );
        resources.forEach(
            (path, content) -> writes.add(
                DataProvider.saveStable(
                    cache, content, output.resolve(path + ".json")
                )
            )
        );
        return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
    }

    private static void generateNeoEcoDustTags(Map<String, JsonObject> resources) {
        Map<ResourceLocation, JsonArray> removals = new LinkedHashMap<>();
        for (String material : List.of("iron", "tungsten", "aluminum", "aluminium")) {
            String dust = "neoecoae:" + material + "_dust";
            for (
                String tag : List.of(
                    "forge:dusts",
                    "c:dusts",
                    "forge:dusts/" + material,
                    "c:dusts/" + material,
                    "neoecoae:compat/gt/" + material + "_dusts"
                )
            ) {
                removeFromTag(removals, tag, dust);
            }
        }
        removeFromTag(removals, "neoecoae:compat/gt/aluminium_dusts", "neoecoae:aluminum_dust");
        removals.forEach(
            (tag, items) -> resources.put(
                NeoEcoDustTagPack.DIRECTORY + "/data/" + tag.getNamespace() + "/tags/items/" + tag.getPath(),
                object("replace", false, "values", array(), "remove", items)
            )
        );
    }

    private static void removeFromTag(Map<ResourceLocation, JsonArray> removals, String tag, String item) {
        removals.computeIfAbsent(new ResourceLocation(tag), key -> new JsonArray())
            .add(object("id", item, "required", false));
    }

    private static void generateBlock(Map<String, JsonObject> resources, String[] row) {
        resources.put(
            ASSETS + "blockstates/" + row[0],
            object("variants", object("", object("model", row[1])))
        );
        var pool = object(
            "bonus_rolls",
            0,
            "rolls",
            1,
            "conditions",
            array(object("condition", "minecraft:survives_explosion")),
            "entries",
            array(object("type", "minecraft:item", "name", "gtlmodular:" + row[0]))
        );
        resources.put(
            DATA + "loot_tables/blocks/" + row[0],
            object("type", "minecraft:block", "pools", array(pool))
        );
    }

    private static void generateModels(Map<String, JsonObject> resources) {
        var helper = new ExistingFileHelper(List.of(), Set.of(), false, null, null);
        Map<String, ModelBuilder<?>> models = new LinkedHashMap<>();
        rows(
            "models.tsv",
            4,
            row -> {
                var id = new ResourceLocation("gtlmodular", row[0]);
                ModelBuilder<?> model = row[0].startsWith("item/") ? new ItemModelBuilder(id, helper) :
                    new BlockModelBuilder(id, helper);
                model.parent(new ModelFile.UncheckedModelFile(new ResourceLocation(row[1])));
                if (!row[2].isEmpty()) model.renderType(row[2]);
                for (String texture : tokens(row[3])) {
                    var entry = texture.split("=", 2);
                    model.texture(entry[0], entry[1]);
                }
                models.put(row[0], model);
            }
        );

        Map<String, JsonObject> definitions = new LinkedHashMap<>();
        models.forEach(
            (path, model) -> {
                var json = model.toJson();
                definitions.put(path, json);
                resources.put(ASSETS + "models/" + path, json);
            }
        );

        rows(
            "model-elements.tsv",
            4,
            row -> {
                var model = Objects.requireNonNull(definitions.get(row[0]), row[0]);
                if (!model.has("elements")) model.add("elements", new JsonArray());
                var faces = new JsonObject();
                for (String spec : tokens(row[3])) {
                    String[] parts = spec.split("\\|", -1);
                    var face = object("uv", vector(parts[1]), "texture", parts[2]);
                    if (!parts[3].isEmpty()) face.addProperty("cullface", parts[3]);
                    if (!parts[4].isEmpty())
                        face.addProperty("tintindex", Integer.parseInt(parts[4]));
                    if (!parts[5].isEmpty())
                        face.addProperty("emissivity", Integer.parseInt(parts[5]));
                    faces.add(parts[0], face);
                }
                model.getAsJsonArray("elements")
                    .add(
                        object(
                            "from",
                            vector(row[1]),
                            "to",
                            vector(row[2]),
                            "faces",
                            faces
                        )
                    );
            }
        );
    }

    private static JsonArray vector(String value) {
        var result = new JsonArray();
        for (String part : value.split(",")) result.add(Double.parseDouble(part));
        return result;
    }

    static List<String> tokens(String field) {
        return field.isEmpty() ? List.of() : List.of(field.split(";", -1));
    }

    static void rows(String file, int columns, Consumer<String[]> consume) {
        var resource = Objects.requireNonNull(ModDataGenerator.class.getResourceAsStream(file), file);
        try (var input = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
            int lineNumber = 0;
            for (String line; (line = input.readLine()) != null;) {
                lineNumber++;
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] parts = line.split("\t", -1);
                try {
                    int fields = parts.length;
                    if (fields > columns) {
                        throw new IllegalArgumentException(
                            "Expected at most " + columns + " columns"
                        );
                    }
                    if (fields < columns) {
                        parts = Arrays.copyOf(parts, columns);
                        Arrays.fill(parts, fields, columns, "");
                    }
                    consume.accept(parts);
                } catch (RuntimeException failure) {
                    throw new IllegalArgumentException(file + ":" + lineNumber, failure);
                }
            }
        } catch (IOException failure) {
            throw new IllegalStateException(file, failure);
        }
    }

    static JsonObject object(Object... entries) {
        var object = new JsonObject();
        for (int i = 0; i < entries.length; i += 2) {
            Object value = entries[i + 1];
            JsonElement element = value instanceof JsonElement json ? json :
                value instanceof Number number ? new JsonPrimitive(number) :
                    value instanceof Boolean bool ? new JsonPrimitive(bool) : new JsonPrimitive((String) value);
            object.add((String) entries[i], element);
        }
        return object;
    }

    static JsonArray array(JsonElement... elements) {
        var array = new JsonArray();
        for (JsonElement element : elements) array.add(element);
        return array;
    }
}
