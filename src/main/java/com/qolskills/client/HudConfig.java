package com.qolskills.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Config del cliente (config/qolskills-client.toml): estilo de la HUD. */
public final class HudConfig {
    public enum Style { ICONS, BARS }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLED = B
            .comment("Reemplaza vida, armadura, comida, aire y experiencia por la HUD de QoL & Skills (con capas de colores).",
                     "Replaces health, armor, food, air and XP with the QoL & Skills HUD (colored overflow layers).")
            .define("customHud", true);
    public static final ModConfigSpec.EnumValue<Style> STYLE = B
            .comment("ICONS = icono por icono como vanilla (lo que pasa de 20 se pinta encima en otro color)",
                     "BARS  = barras que se llenan")
            .defineEnum("hudStyle", Style.ICONS);
    public static final ModConfigSpec.BooleanValue NUMBERS = B
            .comment("Números dentro de las barras (modo BARS) / numbers inside the bars")
            .define("barNumbers", true);

    public static final ModConfigSpec.IntValue FPS = B
            .comment("FPS de la HUD en modo barras (0 = cada frame). 30 se ve igual y cuesta mucho menos / HUD refresh rate")
            .defineInRange("hudFps", 30, 0, 240);

    static int fps() { try { return FPS.get(); } catch (IllegalStateException e) { return 30; } }

    static void setFps(int v) { try { FPS.set(v); } catch (IllegalStateException ignored) {} }

    public static final ModConfigSpec.EnumValue<DynLights.Mode> DYN_MODE = B
            .comment("Luz dinámica (solo en tu pantalla; no cambia dónde aparecen los mobs): OFF, SLOW, FAST, REALTIME")
            .defineEnum("dynamicLights", DynLights.Mode.FAST);
    public static final ModConfigSpec.BooleanValue DYN_ITEMS = B
            .comment("Luz dinámica también de objetos tirados y entidades en llamas")
            .define("dynamicLightsItems", true);

    public static final ModConfigSpec.BooleanValue JEI_ALWAYS = B
            .comment("JEI: lista de ingredientes siempre visible (false = solo al buscar) / JEI list always visible")
            .define("jeiAlwaysVisible", false);

    static boolean jeiAlways() { try { return JEI_ALWAYS.get(); } catch (IllegalStateException e) { return false; } }

    static void setJeiAlways(boolean v) { try { JEI_ALWAYS.set(v); } catch (IllegalStateException ignored) {} }

    /** Elementos de la interfaz con color propio (ARGB). Los slots vienen transparentes (sin tinte). */
    public enum Element {
        HEALTH(0xFFD83030), ABSORPTION(0xFFFFD040), ARMOR(0xFFB8C4D0), FOOD(0xFFC8802C), SATURATION(0xFFFFE070),
        AIR(0xFF9FE4FF), STAMINA(0xFFFFF4A8), XP(0xFF80FF20),
        SLOT_INVENTORY(0x00FFFFFF), SLOT_HOTBAR(0x00FFFFFF), SLOT_ARMOR(0x00FFFFFF), SLOT_OFFHAND(0x00FFFFFF),
        SLOT_CURIOS(0x00FFFFFF), SLOT_CONTAINER(0x00FFFFFF),
        // fondos (tinte que multiplica: blanco = como vanilla) y barra rápida del modo barras
        GUI_PANEL(0xFFFFFFFF), SECONDARY_PANEL(0xFFFFFFFF), SLOT_SECONDARY(0x00FFFFFF),
        // barra rápida: colores del inventario vanilla (gris claro), con el diseño plano del modo barras
        HOTBAR_FRAME(0xFFC6C6C6), HOTBAR_SLOT(0xFF8B8B8B), HOTBAR_SELECTED(0xFFDADADA);

        /** ¿Tinte que multiplica (fondos con textura)? */
        public boolean multiply() { return this == GUI_PANEL || this == SECONDARY_PANEL; }

        public final int def;

        Element(int def) { this.def = def; }

        public String key() { return "qolskills.color." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    private static final java.util.Map<Element, ModConfigSpec.ConfigValue<String>> COLORS = new java.util.EnumMap<>(Element.class);
    private static final int[] CACHE = new int[Element.values().length];
    private static final boolean[] CACHED = new boolean[Element.values().length];

    static {
        B.comment("Colores de la interfaz (#AARRGGBB) / UI colors").push("colors");
        for (Element el : Element.values())
            COLORS.put(el, B.define(el.name().toLowerCase(java.util.Locale.ROOT), String.format("#%08X", el.def)));
        B.pop();
    }

    public static int color(Element el) {
        int i = el.ordinal();
        if (CACHED[i]) return CACHE[i];
        int v = el.def;
        try {
            v = (int) Long.parseLong(COLORS.get(el).get().replace("#", ""), 16);
            CACHED[i] = true;
            if (v == oldDefault(el)) { v = el.def; setColor(el, v); }   // los oscuros de antes pasan a los nuevos por defecto
        } catch (Exception ignored) {}
        CACHE[i] = v;
        return v;
    }

    private static int oldDefault(Element el) {
        return switch (el) { case HOTBAR_FRAME -> 0xC0000000; case HOTBAR_SLOT -> 0x90181820; case HOTBAR_SELECTED -> 0xE0303848; default -> 1; };
    }

    public static void setColor(Element el, int argb) {
        CACHE[el.ordinal()] = argb;
        CACHED[el.ordinal()] = true;
        try {
            COLORS.get(el).set(String.format("#%08X", argb));
        } catch (IllegalStateException ignored) {}
    }

    public static void save() {
        try { SPEC.save(); } catch (IllegalStateException ignored) {}
    }

    static void setEnabled(boolean v) { try { ENABLED.set(v); } catch (IllegalStateException ignored) {} }

    static void setNumbers(boolean v) { try { NUMBERS.set(v); } catch (IllegalStateException ignored) {} }

    public static final ModConfigSpec SPEC = B.build();

    private HudConfig() {}

    /** La HUD propia ya no se puede apagar (los modos son Barras y Vanilla). */
    static boolean enabled() { return true; }

    static Style style() {
        try { return STYLE.get(); } catch (IllegalStateException e) { return Style.ICONS; }
    }

    static boolean numbers() {
        try { return NUMBERS.get(); } catch (IllegalStateException e) { return true; }
    }

    static void toggleStyle() {
        try {
            STYLE.set(style() == Style.ICONS ? Style.BARS : Style.ICONS);
            SPEC.save();
        } catch (IllegalStateException ignored) {}
    }
}
