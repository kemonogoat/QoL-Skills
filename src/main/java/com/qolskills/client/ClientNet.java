package com.qolskills.client;

import com.qolskills.CosmeticData;
import com.qolskills.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

public final class ClientNet {
    /** Lo que dice el servidor: true = la armadura secundaria puede dar efectos. */
    public static boolean serverEffects = false;

    public static void skills(Net.SkillSync p) {
        var pl = Minecraft.getInstance().player;
        if (pl == null) return;
        var d = com.qolskills.skills.SkillData.get(pl);
        long fresh = p.nodes() & ~d.nodes;
        d.nodes = p.nodes();
        if (fresh != 0 && Minecraft.getInstance().screen instanceof SkillsScreen) SkillsScreen.unlocked(fresh);   // animación de desbloqueo
    }

    public static void handle(Net.Sync p) {
        var level = Minecraft.getInstance().level;
        if (level == null || p.items().size() != 4) return;
        if (level.getEntity(p.entity()) instanceof Player pl) {
            CosmeticData d = CosmeticData.get(pl);
            for (int i = 0; i < 4; i++) d.items.set(i, p.items().get(i));
            d.flags = p.flags();
            if (pl == Minecraft.getInstance().player) serverEffects = p.effects();
        }
    }
}
