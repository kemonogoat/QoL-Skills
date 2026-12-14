package com.qolskills.skills;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Nodos del árbol. Alrededor del jugador hay 5 conectores grises equidistantes (ver {@link Skill}) pegados al círculo
 * central; de cada uno salen sus líneas.
 * Ataque, Fuerza y Defensa tienen una línea principal de 5 tiers (madera, piedra, hierro/cobre/oro, diamante, netherita)
 * cuyo Tier I viene de serie. Las líneas se curvan un poco (en espiral) y el conjunto queda casi circular.
 * Posición (ux, uy) en unidades del árbol relativas al centro; y hacia abajo.
 */
public enum SkillNode {
    // ---- A · Ataque: espadas; arcos y ballestas (T2), armas de fuego (T3), tridente (T4)
    ATK_1(Skill.ATTACK, 1, null, 0, Items.WOODEN_SWORD),
    ATK_2(Skill.ATTACK, 2, "ATK_1", 0, Items.STONE_SWORD),
    ATK_3(Skill.ATTACK, 3, "ATK_2", 0, Items.IRON_SWORD),
    ATK_4(Skill.ATTACK, 4, "ATK_3", 0, Items.DIAMOND_SWORD),
    ATK_5(Skill.ATTACK, 5, "ATK_4", 0, Items.NETHERITE_SWORD),
    ATK_6(Skill.ATTACK, 6, "ATK_5", 0, Items.NETHER_STAR),   // Ultimate: armas de mods más fuertes que la netherita
    BOWS(Skill.ATTACK, 1, "ATK_2", -1, Items.BOW),
    GUNS(Skill.ATTACK, 1, "ATK_3", 1, Items.GUNPOWDER),
    TRIDENT(Skill.ATTACK, 1, "ATK_4", -1, Items.TRIDENT),
    // ---- B · Fuerza: herramientas; oxígeno (altura) y minería profunda salen del conector
    STR_1(Skill.STRENGTH, 1, null, 0, Items.WOODEN_PICKAXE),
    STR_2(Skill.STRENGTH, 2, "STR_1", 0, Items.STONE_PICKAXE),
    STR_3(Skill.STRENGTH, 3, "STR_2", 0, Items.IRON_PICKAXE),
    STR_4(Skill.STRENGTH, 4, "STR_3", 0, Items.DIAMOND_PICKAXE),
    STR_5(Skill.STRENGTH, 5, "STR_4", 0, Items.NETHERITE_PICKAXE),
    STR_6(Skill.STRENGTH, 6, "STR_5", 0, Items.NETHER_STAR),   // Ultimate: herramientas de mods mejores que la netherita
    OXY_1(Skill.STRENGTH, 1, null, -1, Items.GLASS_BOTTLE),
    OXY_2(Skill.STRENGTH, 2, "OXY_1", -1, Items.GLASS_BOTTLE),
    OXY_3(Skill.STRENGTH, 3, "OXY_2", -1, Items.GLASS_BOTTLE),
    DEEP_1(Skill.STRENGTH, 1, null, 1, Items.DEEPSLATE),
    DEEP_2(Skill.STRENGTH, 2, "DEEP_1", 1, Items.DEEPSLATE),
    DEEP_3(Skill.STRENGTH, 3, "DEEP_2", 1, Items.DEEPSLATE),
    // ---- C · Defensa: armaduras; escudo
    DEF_1(Skill.DEFENSE, 1, null, 0, Items.LEATHER_CHESTPLATE),
    // sin malla: de cuero directo a hierro (la malla se pide con el de hierro); los nombres siguen el material
    DEF_3(Skill.DEFENSE, 2, "DEF_1", 0, Items.IRON_CHESTPLATE),
    DEF_4(Skill.DEFENSE, 3, "DEF_3", 0, Items.DIAMOND_CHESTPLATE),
    DEF_5(Skill.DEFENSE, 4, "DEF_4", 0, Items.NETHERITE_CHESTPLATE),
    DEF_6(Skill.DEFENSE, 5, "DEF_5", 0, Items.NETHER_STAR),   // Ultimate: armaduras de mods mejores que la netherita
    SHIELD(Skill.DEFENSE, 1, "DEF_3", -1, Items.SHIELD),
    TAME(Skill.DEFENSE, 1, "DEF_1", -1, Items.LEAD),
    // Vida máxima: +10 corazones por tier (de 10 a 50)
    HP_1(Skill.DEFENSE, 1, null, 1, Items.GOLDEN_APPLE, Attributes.MAX_HEALTH, 20, Operation.ADD_VALUE),
    HP_2(Skill.DEFENSE, 2, "HP_1", 1, Items.GOLDEN_APPLE, Attributes.MAX_HEALTH, 20, Operation.ADD_VALUE),
    HP_3(Skill.DEFENSE, 3, "HP_2", 1, Items.GOLDEN_APPLE, Attributes.MAX_HEALTH, 20, Operation.ADD_VALUE),
    HP_4(Skill.DEFENSE, 4, "HP_3", 1, Items.ENCHANTED_GOLDEN_APPLE, Attributes.MAX_HEALTH, 20, Operation.ADD_VALUE),
    HP_5(Skill.DEFENSE, 5, "HP_4", 1, Items.ENCHANTED_GOLDEN_APPLE, Attributes.MAX_HEALTH, 20, Operation.ADD_VALUE),
    // ---- D · Agilidad: 3 líneas directas desde el conector
    WALL_1(Skill.AGILITY, 1, null, -1, "skill/walljump"),
    WALL_2(Skill.AGILITY, 2, "WALL_1", -1, "skill/walljump"),
    WALL_3(Skill.AGILITY, 3, "WALL_2", -1, "skill/walljump"),
    STAM_1(Skill.AGILITY, 1, null, 0, "skill/stamina"),
    STAM_2(Skill.AGILITY, 2, "STAM_1", 0, "skill/stamina"),
    STAM_3(Skill.AGILITY, 3, "STAM_2", 0, "skill/stamina"),
    STAM_4(Skill.AGILITY, 4, "STAM_3", 0, "skill/stamina"),
    STAM_5(Skill.AGILITY, 5, "STAM_4", 0, "skill/stamina"),
    DASH_1(Skill.AGILITY, 1, null, 1, "skill/dash"),
    DASH_2(Skill.AGILITY, 2, "DASH_1", 1, "skill/dash"),
    DASH_3(Skill.AGILITY, 3, "DASH_2", 1, "skill/dash"),
    DASH_4(Skill.AGILITY, 4, "DASH_3", 1, "skill/dash_immune"),
    // ---- E · Magia: multiplicador de XP, libros (encantar libros, encantamientos de nivel 30) y objetos mágicos
    XP_1(Skill.MAGIC, 1, null, -1, Items.EXPERIENCE_BOTTLE),
    XP_2(Skill.MAGIC, 2, "XP_1", -1, Items.EXPERIENCE_BOTTLE),
    XP_3(Skill.MAGIC, 3, "XP_2", -1, Items.EXPERIENCE_BOTTLE),
    PEARL(Skill.MAGIC, 1, null, 1, Items.ENDER_PEARL),
    ENCHANT(Skill.MAGIC, 2, "PEARL", 1, Items.ENCHANTING_TABLE),
    POTION(Skill.MAGIC, 3, "ENCHANT", 1, Items.POTION),
    // los libros salen de la mesa de encantamientos, hacia abajo (después de ENCHANT: su posición depende de la de él)
    BOOK_1(Skill.MAGIC, 1, "ENCHANT", -1, Items.BOOK),
    BOOK_2(Skill.MAGIC, 2, "BOOK_1", -1, Items.ENCHANTED_BOOK),
    BOOK_3(Skill.MAGIC, 3, "BOOK_2", -1, Items.LAPIS_LAZULI);

    /** Radios (unidades del árbol): círculo central, conectores, nodos y puntas de línea. */
    public static final float CENTER_R = 2.3f, CONN_R = 0.62f;
    private static final float SWIRL = 0.04f;

    public final Skill branch;
    public final int tier;
    private final String parentName;
    /** Lado hacia el que sale la línea respecto a su origen: 0 = recto, -1 / 1 = a cada lado. */
    public final int side;
    public final Item icon;
    /** Sprite propio (gui/sprites/...) en lugar del ítem, o null. */
    public final String sprite;
    public final Holder<Attribute> attr;
    public final double amount;
    public final Operation op;
    /** Posición cartesiana y polar (radio, ángulo) para dibujar las líneas curvas. */
    public float ux, uy, pr, pa;

    SkillNode(Skill branch, int tier, String parent, int side, Item icon) { this(branch, tier, parent, side, icon, null, null, 0, null); }

    SkillNode(Skill branch, int tier, String parent, int side, String sprite) { this(branch, tier, parent, side, null, sprite, null, 0, null); }

    SkillNode(Skill branch, int tier, String parent, int side, Item icon, Holder<Attribute> attr, double amount, Operation op) {
        this(branch, tier, parent, side, icon, null, attr, amount, op);
    }

    SkillNode(Skill branch, int tier, String parent, int side, Item icon, String sprite, Holder<Attribute> attr, double amount, Operation op) {
        this.branch = branch; this.tier = tier; this.parentName = parent; this.side = side; this.icon = icon; this.sprite = sprite;
        this.attr = attr; this.amount = amount; this.op = op;
    }

    /** Nodo anterior, o null si sale directamente del conector de la rama. */
    public SkillNode parent() { return parentName == null ? null : valueOf(parentName); }

    /** De serie (Tier I de Ataque, Fuerza y Defensa). */
    public boolean root() { return main() && tier == 1; }

    /** ¿Es de la línea principal (desbloquea equipo por material)? */
    public boolean main() { return name().matches("(ATK|STR|DEF)_\\d"); }

    public long bit() { return 1L << ordinal(); }

    /** Texto del tooltip: solo lo que añade este tier. */
    public String descKey() { return "qolskills.node." + name().toLowerCase(java.util.Locale.ROOT) + ".desc"; }

    public String key() { return "qolskills.node." + name().toLowerCase(java.util.Locale.ROOT).replaceAll("_\\d$", ""); }

    /** Nodo que desbloquea ese tier de material (en Defensa la malla va con el hierro). */
    public static SkillNode main(Skill s, int tier) {
        int t = Math.max(1, Math.min(6, tier));
        if (s == Skill.DEFENSE && t == 2) t = 3;
        return valueOf((s == Skill.ATTACK ? "ATK_" : s == Skill.STRENGTH ? "STR_" : "DEF_") + t);
    }

    public static String roman(int t) { return switch (t) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V"; default -> "VI"; }; }

    /** Todos los círculos del mismo tamaño que los conectores de donde salen. */
    public float radius() { return CONN_R; }

    /** Conector de una rama: radio y ángulo polares (pegado al círculo central). */
    public static float connR() { return CENTER_R + CONN_R; }

    public static float connA(Skill s) { return (float) Math.toRadians(s.angle); }

    static {
        // Cada línea: radio creciente y ángulo que se abre hacia su lado + un giro común (espiral suave).
        int[] k = new int[values().length];
        SkillNode[] base = new SkillNode[values().length];
        for (SkillNode n : values()) {
            SkillNode p = n.parent();
            if (p != null && p.ordinal() > n.ordinal()) throw new IllegalStateException(n + " va antes que su padre " + p);
            if (p != null && p.side == n.side) {   // sigue la misma línea
                k[n.ordinal()] = k[p.ordinal()] + 1;
                base[n.ordinal()] = base[p.ordinal()];
            } else {
                k[n.ordinal()] = 1;
                base[n.ordinal()] = p;
            }
            int i = k[n.ordinal()];
            SkillNode b = base[n.ordinal()];
            if (b == null) {   // desde el conector
                n.pr = 7.4f + (i - 1) * 2.6f;
                n.pa = connA(n.branch) + n.side * 0.42f + SWIRL * i;
            } else {
                n.pr = b.pr + 1.6f + (i - 1) * 2.6f;
                n.pa = b.pa + n.side * 0.24f + SWIRL * 0.6f * i;
            }
            n.ux = (float) Math.cos(n.pa) * n.pr;
            n.uy = (float) Math.sin(n.pa) * n.pr;
        }
    }

    /** Texto del efecto (para el tooltip). */
    public String amountText() {
        if (attr == null) return SkillNode.roman(tier);
        double a = amount * tier;
        if (op != Operation.ADD_VALUE) return "+" + Math.round(a * 100) + "%";
        return "+" + (a == Math.floor(a) ? String.valueOf((int) a) : String.valueOf(a));
    }
}
