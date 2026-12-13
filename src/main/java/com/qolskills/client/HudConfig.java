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

    public static final ModConfigSpec SPEC = B.build();

    private HudConfig() {}

    static boolean enabled() {
        try { return ENABLED.get(); } catch (IllegalStateException e) { return true; }
    }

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
