package com.qolskills.skills;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Config del árbol (config/qolskills-server.toml; el servidor la manda a los clientes). */
public final class SkillConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> MAIN_COSTS = B
            .comment("Niveles de XP de los Tier II, III, IV y V de Ataque, Fuerza y Defensa / XP levels for main tiers II-V")
            .defineList("mainTierCosts", List.of(5, 10, 18, 30), o -> o instanceof Integer i && i >= 0);
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> SIDE_COSTS = B
            .comment("Niveles de XP de los tiers I-V de las subramas (arcos, armas, escudo, magia, oxígeno, minería profunda, muro, stamina, dash...)")
            .defineList("sideTierCosts", List.of(4, 7, 11, 16, 22), o -> o instanceof Integer i && i >= 0);
    public static final ModConfigSpec.BooleanValue AUTO = B
            .comment("Requisitos automáticos por material para armas, herramientas y armaduras (también de otros mods):",
                     "madera/cuero I, piedra/malla II, hierro/cobre/oro III, diamante IV, netherita V.",
                     "Arcos y ballestas piden 'Arcos', el tridente 'Tridente', el escudo 'Escudo' y las armas de Scorched Guns / TaCZ 'Armas de fuego'.")
            .define("autoRequirements", true);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> REQUIREMENTS = B
            .comment("Requisitos escritos (mandan sobre los automáticos): \"id_del_item = requisito, requisito\"",
                     "Requisitos: attack:N, strength:N, defense:N (tier 1-5 de la línea principal) o un nodo: bows, trident, guns,",
                     "shield, pearl, enchant, potion, xp_1..3, wis_1..3, oxy_1..3, deep_1..3, wall_1..3, stam_1..5, dash_1..4. \"id =\" sin nada = sin requisito.")
            .defineListAllowEmpty("itemRequirementsV4", List.of(
                    "minecraft:mace = attack:4",
                    "minecraft:elytra = defense:3, dash_1",
                    "minecraft:totem_of_undying = defense:3",
                    "minecraft:turtle_helmet = defense:3"), o -> o instanceof String);


    // ---- oxígeno por altura (estilo Thin Air, solo alturas)
    public static final ModConfigSpec.BooleanValue OXYGEN;
    public static final ModConfigSpec.IntValue HIGH_Y, LOW_Y, OXY_RANGE;
    // ---- minería profunda
    public static final ModConfigSpec.BooleanValue DEEP;
    public static final ModConfigSpec.ConfigValue<List<? extends Double>> DEEP_PENALTY;
    public static final ModConfigSpec.DoubleValue DEEP_EFFICIENCY;

    static {
        B.push("oxygen");
        OXYGEN = B.comment("Aire enrarecido: muy arriba y muy abajo (en dimensiones con cielo) te ahogas sin respirador.",
                "Thin air: very high and very deep you run out of air unless you wear a respirator.").define("enabled", true);
        HIGH_Y = B.comment("Por encima de esta altura el aire es escaso / thin air above this Y").defineInRange("thinAirAboveY", 200, -2048, 4096);
        LOW_Y = B.comment("Por debajo de esta altura el aire es escaso / thin air below this Y").defineInRange("thinAirBelowY", 0, -2048, 4096);
        OXY_RANGE = B.comment("Bloques que cada tier de Oxígeno (I-III) amplía hacia arriba y hacia abajo").defineInRange("blocksPerTier", 15, 0, 512);
        B.pop();
        B.push("deepMining");
        DEEP = B.comment("Cuanto más hondo (desde Y 0 hasta el fondo del mundo) más lento se pica la piedra.").define("enabled", true);
        DEEP_PENALTY = B.comment("Lentitud en el fondo del mundo sin la habilidad y con Minería profunda I, II, III (0 = normal, 0.5 = la mitad de rápido)")
                .defineList("penaltyByTier", List.of(0.55, 0.40, 0.27, 0.15), o -> o instanceof Double dd && dd >= 0 && dd < 1);
        DEEP_EFFICIENCY = B.comment("Cuánta lentitud quita cada nivel de Eficiencia del pico").defineInRange("perEfficiencyLevel", 0.03, 0, 1);
        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    private SkillConfig() {}

    private static int pick(ModConfigSpec.ConfigValue<List<? extends Integer>> v, int i, int def) {
        try {
            var l = v.get();
            return l.isEmpty() ? def : l.get(Math.min(l.size() - 1, Math.max(0, i))).intValue();
        } catch (IllegalStateException e) {
            return def;
        }
    }

    public static <T> T get(java.util.function.Supplier<T> v, T def) {
        try { return v.get(); } catch (IllegalStateException e) { return def; }
    }

    public static double deepPenalty(int tier) {
        var l = get(DEEP_PENALTY, List.<Double>of());
        return l.isEmpty() ? 0 : l.get(Math.min(l.size() - 1, Math.max(0, tier))).doubleValue();
    }

    /** Niveles de XP de un nodo. */
    public static int cost(SkillNode n) {
        if (n.main()) return pick(MAIN_COSTS, n.tier - 2, 5 * (n.tier - 1));
        return pick(SIDE_COSTS, n.tier - 1, 4 + 4 * (n.tier - 1));
    }
}
