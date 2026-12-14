package com.qolskills.skills;

import com.qolskills.QolSkills;
import net.minecraft.resources.ResourceLocation;

/**
 * Las 5 ramas del árbol, equidistantes (72°) alrededor del jugador, en el sentido de las agujas del reloj:
 * A Ataque (arriba-izq.), B Fuerza (arriba-der.), C Defensa (derecha), E Magia (abajo), D Agilidad (izquierda).
 */
public enum Skill {
    ATTACK("attack", 0xFFE05050, -126),
    STRENGTH("strength", 0xFFE0A040, -54),
    DEFENSE("defense", 0xFF6FA8DC, 18),
    AGILITY("agility", 0xFF7FE0C0, 162),
    MAGIC("magic", 0xFFB58CFF, 90);

    public final String id;
    public final int color;
    /** Ángulo del conector en grados (pantalla: 0 = derecha, 90 = abajo). */
    public final float angle;

    Skill(String id, int color, float angle) { this.id = id; this.color = color; this.angle = angle; }

    public static Skill byId(String s) {
        for (Skill k : values()) if (k.id.equalsIgnoreCase(s.trim())) return k;
        return switch (s.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "mining", "gathering", "farming", "building" -> STRENGTH;
            default -> null;
        };
    }

    public String key() { return "qolskills.skill." + id; }

    /** Sprite del símbolo de la rama. */
    public ResourceLocation sprite() { return QolSkills.id("branch_" + id); }
}
