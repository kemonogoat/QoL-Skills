package com.qolskills.social;

import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Por defecto el tab muestra la vida de cada jugador (si nadie puso otro marcador en el tab). */
public final class TabHealth {
    private TabHealth() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            var sb = e.getServer().getScoreboard();
            if (sb.getDisplayObjective(DisplaySlot.LIST) != null) return;
            var obj = sb.getObjective("qol_health");
            if (obj == null) obj = sb.addObjective("qol_health", ObjectiveCriteria.HEALTH, Component.literal("❤"),
                    ObjectiveCriteria.RenderType.HEARTS, true, null);
            sb.setDisplayObjective(DisplaySlot.LIST, obj);
        });
    }
}
