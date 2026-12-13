package com.qolskills;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue COSMETIC_EFFECTS = B
            .comment("true  = la armadura secundaria aplica sus atributos reales (armadura, dureza, etc.).",
                     "        Cada jugador puede negar el efecto de cada pieza con el check de la esquina inferior del slot.",
                     "false = la armadura secundaria es solo visual: en el slot sale un candado con 'Server disables secondary effect' (por defecto).",
                     "true  = secondary armor applies its real attributes; players can turn each piece off with the check.",
                     "false = secondary armor is visual only; a lock 'Server disables secondary effect' is shown.")
            .define("secondaryArmorGivesEffects", false);

    public static final ModConfigSpec SPEC = B.build();
}
