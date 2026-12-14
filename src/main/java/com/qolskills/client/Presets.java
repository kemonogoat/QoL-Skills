package com.qolskills.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.loading.FMLPaths;

/** Presets de colores de la interfaz (config/qolskills-presets.json). */
final class Presets {
    private static Map<String, Map<String, String>> all;

    private Presets() {}

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("qolskills-presets.json"); }

    private static Map<String, Map<String, String>> load() {
        if (all != null) return all;
        all = new LinkedHashMap<>();
        try {
            if (Files.exists(file())) {
                JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
                for (var e : o.entrySet()) {
                    Map<String, String> m = new LinkedHashMap<>();
                    for (var c : e.getValue().getAsJsonObject().entrySet()) m.put(c.getKey(), c.getValue().getAsString());
                    all.put(e.getKey(), m);
                }
            }
        } catch (Exception e) {
            com.qolskills.QolSkills.LOG.warn("Presets de colores ilegibles", e);
        }
        return all;
    }

    private static void save() {
        JsonObject o = new JsonObject();
        for (var e : load().entrySet()) {
            JsonObject m = new JsonObject();
            e.getValue().forEach(m::addProperty);
            o.add(e.getKey(), m);
        }
        try { Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(o)); } catch (Exception ignored) {}
    }

    static List<String> names() { return new ArrayList<>(load().keySet()); }

    static void store(String name) {
        Map<String, String> m = new LinkedHashMap<>();
        for (HudConfig.Element el : HudConfig.Element.values()) m.put(el.name(), String.format("#%08X", HudConfig.color(el)));
        load().put(name, m);
        save();
    }

    static void apply(String name) {
        Map<String, String> m = load().get(name);
        if (m == null) return;
        for (HudConfig.Element el : HudConfig.Element.values()) {
            String v = m.get(el.name());
            if (v == null) continue;
            try { HudConfig.setColor(el, (int) Long.parseLong(v.replace("#", ""), 16)); } catch (NumberFormatException ignored) {}
        }
        HudConfig.save();
    }

    static void delete(String name) {
        if (load().remove(name) != null) save();
    }
}
