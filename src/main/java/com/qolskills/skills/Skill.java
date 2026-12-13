package com.qolskills.skills;

import com.qolskills.QolSkills;
import net.minecraft.resources.ResourceLocation;

/** Las 4 ramas del árbol: A Ataque arriba-izq., B Fuerza arriba-der., C Defensa abajo-der., D Agilidad abajo-izq. */
public enum Skill {
    ATTACK("attack", 0xFFE05050, -1, -1),
    STRENGTH("strength", 0xFFE0A040, 1, -1),
    DEFENSE("defense", 0xFF6FA8DC, 1, 1),
    AGILITY("agility", 0xFF7FE0C0, -1, 1);

    public final String id;
    public final int color, sx, sy;

    Skill(String id, int color, int sx, int sy) { this.id = id; this.color = color; this.sx = sx; this.sy = sy; }

    public static Skill byId(String s) {
        for (Skill k : values()) if (k.id.equalsIgnoreCase(s.trim())) return k;
        // nombres de la versión anterior
        return switch (s.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "mining", "gathering", "farming", "building" -> STRENGTH;
            case "magic" -> DEFENSE;
            default -> null;
        };
    }

    public String key() { return "qolskills.skill." + id; }

    /** Sprite del símbolo de la rama (espada, puño, busto con escudo, bota alada). */
    public ResourceLocation sprite() { return QolSkills.id("branch_" + id); }
}
