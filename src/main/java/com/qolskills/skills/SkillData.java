package com.qolskills.skills;

import com.qolskills.QolSkills;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Nodos desbloqueados del árbol (bits de SkillNode; las raíces, Tier I, siempre). Se conservan al morir. */
public class SkillData implements INBTSerializable<CompoundTag> {
    public long nodes;

    public static SkillData get(Player p) { return p.getData(QolSkills.SKILLS); }

    public boolean has(SkillNode n) { return n == null || n.root() || (nodes & n.bit()) != 0; }

    /** Se puede desbloquear: aún no lo tiene y tiene el anterior (o sale del conector). */
    public boolean available(SkillNode n) { return !has(n) && has(n.parent()); }

    /** Tier de la línea principal de una rama (1-5). */
    public int tier(Skill s) {
        if (s == Skill.AGILITY) return 1;
        int t = 1;
        while (t < 5 && has(SkillNode.main(s, t + 1))) t++;
        return t;
    }

    /** Nivel de una línea de agilidad / ataque: 0 = nada; si no, el tier más alto. */
    public int line(String prefix) {
        int t = 0;
        for (int i = 1; i <= 5; i++) {
            try { if (has(SkillNode.valueOf(prefix + "_" + i))) t = i; else break; } catch (IllegalArgumentException e) { break; }
        }
        return t;
    }

    /** Orden de los nodos en la versión 2.2.0 (guardados como bits "tree3"), para migrar el progreso. */
    private static final String[] V3 = {"ATK_1", "ATK_2", "ATK_3", "ATK_4", "ATK_5", "REACH_1", "REACH_2", "REACH_3", "REACH_4",
            "SPEED_1", "SPEED_2", "SPEED_3", "GUNS", "BOWS", "TRIDENT", "STR_1", "STR_2", "STR_3", "STR_4", "STR_5",
            "DEF_1", "DEF_2", "DEF_3", "DEF_4", "DEF_5", "AGI", "WALL_1", "WALL_2", "WALL_3", "WALL_4", "WALL_5",
            "STAM_1", "STAM_2", "STAM_3", "STAM_4", "STAM_5", "DASH_1", "DASH_2", "DASH_3", "DASH_4", "DASH_5"};

    private void add(String name) {
        try { nodes |= SkillNode.valueOf(name).bit(); } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (SkillNode n : SkillNode.values()) if ((nodes & n.bit()) != 0) l.add(net.minecraft.nbt.StringTag.valueOf(n.name()));
        t.put("nodes", l);
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag t) {
        nodes = 0;
        if (t.contains("nodes")) {
            for (var e : t.getList("nodes", net.minecraft.nbt.Tag.TAG_STRING)) add(e.getAsString());
        } else if (t.contains("tree3")) {
            long old = t.getLong("tree3");
            for (int i = 0; i < V3.length; i++) if ((old >> i & 1) != 0) add(V3[i]);
        }
    }
}
