package com.qolskills.social;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/**
 * Emojis de Discord (Twemoji): assets/qolskills/emoji.txt, una línea por emoji (= su glifo U+E000 + línea) con sus
 * nombres separados por espacios (el primero es el principal).
 */
public final class Emojis {
    public static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath("qolskills", "emoji");
    /** Nombres principales por índice. */
    public static final List<String> MAIN = new ArrayList<>();
    /** Todos los nombres (con alias) -> índice, en orden. */
    public static final Map<String, Integer> INDEX = new java.util.LinkedHashMap<>();

    static {
        try (var in = Emojis.class.getResourceAsStream("/assets/qolskills/emoji.txt")) {
            if (in != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String l;
                while ((l = r.readLine()) != null) {
                    if (l.isBlank()) continue;
                    String[] ns = l.trim().split(" ");
                    int i = MAIN.size();
                    MAIN.add(ns[0]);
                    for (String n : ns) INDEX.putIfAbsent(n, i);
                }
            }
        } catch (Exception ignored) {}
    }

    private Emojis() {}

    public static MutableComponent glyph(int i) {
        return Component.literal(String.valueOf((char) (0xE000 + i))).withStyle(Style.EMPTY.withFont(FONT).withColor(0xFFFFFF));
    }

    /** Hasta max nombres que empiezan por q (primero) o lo contienen. */
    public static List<Map.Entry<String, Integer>> search(String q, int max) {
        List<Map.Entry<String, Integer>> a = new ArrayList<>(), b = new ArrayList<>();
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (var e : INDEX.entrySet()) {
            if (e.getKey().startsWith(q)) { if (seen.add(e.getValue())) a.add(e); }
            if (a.size() >= max) break;
        }
        if (a.size() < max)
            for (var e : INDEX.entrySet()) {
                if (!e.getKey().startsWith(q) && e.getKey().contains(q) && seen.add(e.getValue())) b.add(e);
                if (a.size() + b.size() >= max) break;
            }
        a.addAll(b);
        return a;
    }
}
