package com.qolskills.skills;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Nodos del árbol. Alrededor del jugador hay 4 conectores grises (A Ataque arriba-izq., B Fuerza arriba-der.,
 * C Defensa abajo-der., D Agilidad abajo-izq.) pegados al círculo central; de cada uno salen sus líneas.
 * Ataque, Fuerza y Defensa tienen una línea principal de 5 tiers (madera, piedra, hierro/cobre/oro, diamante, netherita)
 * cuyo Tier I viene de serie. Las líneas se curvan un poco (en espiral) y el conjunto queda casi circular.
 * Posición (ux, uy) en unidades del árbol relativas al centro; y hacia abajo.
 */
public enum SkillNode {
    // ---- A · Ataque: espadas; alcance, arcos (T2), armas de fuego (T3), tridente (T4)
    ATK_1(Skill.ATTACK, 1, null, 0, Items.WOODEN_SWORD),
    ATK_2(Skill.ATTACK, 2, "ATK_1", 0, Items.STONE_SWORD),
    ATK_3(Skill.ATTACK, 3, "ATK_2", 0, Items.IRON_SWORD),
    ATK_4(Skill.ATTACK, 4, "ATK_3", 0, Items.DIAMOND_SWORD),
    ATK_5(Skill.ATTACK, 5, "ATK_4", 0, Items.NETHERITE_SWORD),
    REACH_1(Skill.ATTACK, 1, "ATK_1", -1, Items.END_ROD, Attributes.ENTITY_INTERACTION_RANGE, 0.5, Operation.ADD_VALUE),
    REACH_2(Skill.ATTACK, 2, "REACH_1", -1, Items.END_ROD, Attributes.ENTITY_INTERACTION_RANGE, 0.5, Operation.ADD_VALUE),
    REACH_3(Skill.ATTACK, 3, "REACH_2", -1, Items.END_ROD, Attributes.ENTITY_INTERACTION_RANGE, 0.5, Operation.ADD_VALUE),
    REACH_4(Skill.ATTACK, 4, "REACH_3", -1, Items.END_ROD, Attributes.ENTITY_INTERACTION_RANGE, 0.5, Operation.ADD_VALUE),
    BOWS(Skill.ATTACK, 1, "ATK_2", 1, Items.BOW),
    GUNS(Skill.ATTACK, 1, "ATK_3", 1, Items.GUNPOWDER),
    TRIDENT(Skill.ATTACK, 1, "ATK_4", -1, Items.TRIDENT),
    // ---- B · Fuerza: herramientas; oxígeno (altura) y minería profunda
    STR_1(Skill.STRENGTH, 1, null, 0, Items.WOODEN_PICKAXE),
    STR_2(Skill.STRENGTH, 2, "STR_1", 0, Items.STONE_PICKAXE),
    STR_3(Skill.STRENGTH, 3, "STR_2", 0, Items.IRON_PICKAXE),
    STR_4(Skill.STRENGTH, 4, "STR_3", 0, Items.DIAMOND_PICKAXE),
    STR_5(Skill.STRENGTH, 5, "STR_4", 0, Items.NETHERITE_PICKAXE),
    OXY_1(Skill.STRENGTH, 1, "STR_1", -1, Items.GLASS_BOTTLE),
    OXY_2(Skill.STRENGTH, 2, "OXY_1", -1, Items.GLASS_BOTTLE),
    OXY_3(Skill.STRENGTH, 3, "OXY_2", -1, Items.GLASS_BOTTLE),
    DEEP_1(Skill.STRENGTH, 1, "STR_1", 1, Items.DEEPSLATE),
    DEEP_2(Skill.STRENGTH, 2, "DEEP_1", 1, Items.DEEPSLATE),
    DEEP_3(Skill.STRENGTH, 3, "DEEP_2", 1, Items.DEEPSLATE),
    // ---- C · Defensa: armaduras; escudo
    DEF_1(Skill.DEFENSE, 1, null, 0, Items.LEATHER_CHESTPLATE),
    DEF_2(Skill.DEFENSE, 2, "DEF_1", 0, Items.CHAINMAIL_CHESTPLATE),
    DEF_3(Skill.DEFENSE, 3, "DEF_2", 0, Items.IRON_CHESTPLATE),
    DEF_4(Skill.DEFENSE, 4, "DEF_3", 0, Items.DIAMOND_CHESTPLATE),
    DEF_5(Skill.DEFENSE, 5, "DEF_4", 0, Items.NETHERITE_CHESTPLATE),
    SHIELD(Skill.DEFENSE, 1, "DEF_2", 1, Items.SHIELD),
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
    DASH_4(Skill.AGILITY, 4, "DASH_3", 1, "skill/dash_immune");

    /** Radios (unidades del árbol): círculo central, conectores, nodos y puntas de línea. */
    public static final float CENTER_R = 2.3f, CONN_R = 0.62f, NODE_R = 0.42f, BIG_R = 0.54f;
    private static final float SWIRL = 0.045f;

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

    public String key() { return "qolskills.node." + name().toLowerCase(java.util.Locale.ROOT).replaceAll("_\\d$", ""); }

    public static SkillNode main(Skill s, int tier) {
        return valueOf((s == Skill.ATTACK ? "ATK_" : s == Skill.STRENGTH ? "STR_" : "DEF_") + Math.max(1, Math.min(5, tier)));
    }

    public static String roman(int t) { return switch (t) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; default -> "V"; }; }

    /** Radio del nodo: las puntas de cada línea un poco más grandes. */
    public float radius() {
        for (SkillNode o : values()) if (o.parent() == this && o.side == side) return NODE_R;
        return BIG_R;
    }

    /** Conector de una rama: radio y ángulo polares (pegado al círculo central). */
    public static float connR() { return CENTER_R + CONN_R; }

    public static float connA(Skill s) { return (float) Math.atan2(s.sy, s.sx); }

    static {
        // Cada línea: radio creciente y ángulo que se abre hacia su lado + un giro común (espiral suave).
        int[] k = new int[values().length];
        SkillNode[] base = new SkillNode[values().length];
        for (SkillNode n : values()) {
            SkillNode p = n.parent();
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
                n.pr = connR() + CONN_R + 1.0f + (i - 1) * 1.85f;
                n.pa = connA(n.branch) + n.side * (0.42f + 0.06f * (i - 1)) + SWIRL * i;
            } else {
                n.pr = b.pr + 1.2f + (i - 1) * 1.6f;
                n.pa = b.pa + n.side * (0.27f + 0.05f * (i - 1)) + SWIRL * 0.6f * i;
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
