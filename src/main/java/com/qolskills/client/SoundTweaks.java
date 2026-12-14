package com.qolskills.client;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * Volumen por sonido (0-100 %), solo en este cliente: para bajar o quitar los que molestan. Se guarda en
 * config/qolskills-sounds.json. También recuerda los últimos 60 sonidos distintos que sonaron.
 */
public final class SoundTweaks {
    private static final Map<ResourceLocation, Float> VOL = new HashMap<>();
    private static final LinkedHashMap<ResourceLocation, Boolean> RECENT = new LinkedHashMap<>(64, 0.75f, true);
    private static final int MAX_RECENT = 60;
    private static List<ResourceLocation> snapshot = List.of();
    private static boolean loaded;

    private SoundTweaks() {}

    private static Path file() { return Minecraft.getInstance().gameDirectory.toPath().resolve("config/qolskills-sounds.json"); }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (!Files.exists(file())) return;
            JsonObject o = new Gson().fromJson(Files.readString(file()), JsonObject.class);
            for (var e : o.entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(e.getKey());
                if (id != null) VOL.put(id, Math.max(0f, Math.min(1f, e.getValue().getAsFloat())));
            }
        } catch (Exception ignored) {}
    }

    private static void save() {
        try {
            JsonObject o = new JsonObject();
            VOL.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> o.addProperty(e.getKey().toString(), e.getValue()));
            Files.createDirectories(file().getParent());
            Files.writeString(file(), new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(o));
        } catch (Exception ignored) {}
    }

    /** Multiplicador de volumen de un sonido (1 = sin tocar). */
    public static float factor(ResourceLocation id) {
        load();
        Float f = VOL.get(id);
        return f == null ? 1f : f;
    }

    public static void set(ResourceLocation id, float f) {
        load();
        f = Math.max(0f, Math.min(1f, Math.round(f * 100) / 100f));
        if (f >= 1f) VOL.remove(id); else VOL.put(id, f);
        save();
    }

    public static void resetAll() { load(); VOL.clear(); save(); }

    public static List<ResourceLocation> modified() {
        load();
        List<ResourceLocation> l = new ArrayList<>(VOL.keySet());
        l.sort(null);
        return l;
    }

    /** Sonó algo (SoundEngine.play). */
    public static synchronized void heard(ResourceLocation id) {
        if (id == null) return;
        RECENT.put(id, Boolean.TRUE);
        if (RECENT.size() > MAX_RECENT) RECENT.remove(RECENT.keySet().iterator().next());
    }

    /** Foto de los últimos sonidos (lo más reciente primero), tomada al abrir la pestaña de Música y sonidos. */
    public static synchronized void snapshot() {
        List<ResourceLocation> l = new ArrayList<>(RECENT.keySet());
        java.util.Collections.reverse(l);
        snapshot = l;
    }

    public static List<ResourceLocation> recent() { return snapshot; }
}
