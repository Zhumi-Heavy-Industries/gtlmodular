package com.gtlmodular.common.machine.pattern.naming;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModFileInfo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class ModLangIndex {

    private ModLangIndex() {}

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();

    private static final String MISSING = "\u0000";

    static String lookup(String namespace, String key) {
        if (namespace == null || namespace.isEmpty() || key == null || key.isEmpty()) {
            return null;
        }
        String cacheKey = namespace + "|" + key;
        String cached = CACHE.get(cacheKey);
        if (cached != null) {
            return MISSING.equals(cached) ? null : cached;
        }
        String value = read(namespace, key);
        CACHE.putIfAbsent(cacheKey, value == null ? MISSING : value);
        return value;
    }

    private static String read(String namespace, String key) {
        ModList mods;
        try {
            mods = ModList.get();
        } catch (Throwable ignored) {
            return null;
        }
        if (mods == null) {
            return null;
        }
        for (String lang : new String[] { "zh_cn", "en_us" }) {
            String value = readFromMods(mods, namespace, lang, key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String readFromMods(ModList mods, String namespace, String lang, String key) {
        try {
            for (IModFileInfo info : mods.getModFiles()) {
                try {
                    Path file = info.getFile()
                        .findResource("assets", namespace, "lang", lang + ".json");
                    if (file == null || !Files.isRegularFile(file)) {
                        continue;
                    }
                    try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                        JsonElement root = JsonParser.parseReader(reader);
                        if (root == null || !root.isJsonObject()) {
                            continue;
                        }
                        JsonObject object = root.getAsJsonObject();
                        JsonElement value = object.get(key);
                        if (value != null && value.isJsonPrimitive()) {
                            String text = value.getAsString();
                            if (text != null && !text.isEmpty()) {
                                return text;
                            }
                        }
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
