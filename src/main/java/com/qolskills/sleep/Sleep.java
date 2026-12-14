package com.qolskills.sleep;

import com.qolskills.Net;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Dormir: en vez de hacerse de día de golpe, el cielo corre rápido hasta que sale el sol (15 s más que vanilla).
 * También guarda quién está abrazando a quién.
 */
public final class Sleep {
    private static final int DURATION = 15 * 20;
    private static final Map<ResourceKey<Level>, double[]> RUN = new HashMap<>();   // {velocidad, acumulado}
    private static final Set<UUID> HUG = new HashSet<>();

    private Sleep() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Sleep::tick);
    }

    /** Solo cuando el ciclo de día está activo (si no, que vanilla haga lo suyo). */
    public static boolean handles(Level l) { return l.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT); }

    private static void tick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l)) return;
        // abrazos: se sueltan al despertar
        for (ServerPlayer p : l.players())
            if (!p.isSleeping() && HUG.remove(p.getUUID())) PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.HugSync(p.getId(), false));

        if (!handles(l)) { RUN.remove(l.dimension()); return; }
        int total = 0, sleeping = 0, deep = 0;
        for (ServerPlayer p : l.players()) {
            if (p.isSpectator()) continue;
            total++;
            if (p.isSleeping()) {
                sleeping++;
                if (p.getSleepTimer() >= 100) deep++;
            }
        }
        int pct = l.getGameRules().getInt(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE);
        int need = Math.max(1, (int) Math.ceil(total * pct / 100.0));
        double[] run = RUN.get(l.dimension());
        if (total == 0 || sleeping < need || deep < need) {
            RUN.remove(l.dimension());
            return;
        }
        long day = l.getDayTime();
        long toMorning = 24000 - Math.floorMod(day, 24000);
        if (run == null) {
            run = new double[]{Math.max(1, toMorning / (double) DURATION), 0};
            RUN.put(l.dimension(), run);
        }
        run[1] += run[0];
        long step = (long) run[1];
        run[1] -= step;
        if (step >= toMorning) {   // amaneció
            l.setDayTime(day + toMorning);
            for (ServerPlayer p : l.players()) if (p.isSleeping()) p.stopSleepInBed(false, false);
            l.updateSleepingPlayerList();
            if (l.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE) && l.isRaining()) l.resetWeatherCycle();
            RUN.remove(l.dimension());
        } else l.setDayTime(day + step);
        var pkt = new ClientboundSetTimePacket(l.getGameTime(), l.getDayTime(), true);
        for (ServerPlayer p : l.players()) p.connection.send(pkt);
    }

    public static void hug(ServerPlayer p, boolean on) {
        if (on && !p.isSleeping()) return;
        if (on) HUG.add(p.getUUID());
        else HUG.remove(p.getUUID());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.HugSync(p.getId(), on));
    }
}
