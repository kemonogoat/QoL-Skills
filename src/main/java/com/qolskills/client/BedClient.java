package com.qolskills.client;

import com.qolskills.Net;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Cama: tercera persona (F5) estando acostado, sin fundido a negro (se ve el cielo correr) y botón de abrazar. */
public final class BedClient {
    private static final Set<Integer> HUGGING = new HashSet<>();
    private static boolean mine;

    private BedClient() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre e) -> {
            if (e.getName().equals(VanillaGuiLayers.SLEEP_OVERLAY)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> {
            if (!(e.getScreen() instanceof InBedChatScreen)) return;
            var mc = Minecraft.getInstance();
            if (mc.options.keyTogglePerspective.matches(e.getKeyCode(), e.getScanCode())) {
                CameraType next = mc.options.getCameraType().cycle();
                mc.options.setCameraType(next);
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (!(e.getScreen() instanceof InBedChatScreen s)) return;
            mine = false;
            e.addListener(Button.builder(Component.translatable("qolskills.bed.hug"), b -> {
                mine = !mine;
                b.setMessage(Component.translatable(mine ? "qolskills.bed.unhug" : "qolskills.bed.hug"));
                PacketDistributor.sendToServer(new Net.Hug(mine));
            }).bounds(s.width / 2 - 100, s.height - 64, 200, 20).build());
            e.addListener(Button.builder(Component.translatable("qolskills.bed.view"), b -> {
                var mc = Minecraft.getInstance();
                mc.options.setCameraType(mc.options.getCameraType().cycle());
            }).bounds(s.width / 2 - 100, s.height - 88, 200, 20).build());
        });
    }

    public static void hug(int entity, boolean on) {
        if (on) HUGGING.add(entity);
        else HUGGING.remove(entity);
    }

    /** +1 si abraza hacia su derecha, -1 hacia su izquierda, 0 si no abraza. */
    public static int hugSide(LivingEntity e) {
        if (!(e instanceof Player p) || !p.isSleeping() || !HUGGING.contains(p.getId())) return 0;
        Direction head = p.getBedOrientation();
        if (head == null) return 0;
        Player best = null;
        double bd = 2.5 * 2.5;
        for (Player o : p.level().players()) {
            if (o == p || !o.isSleeping()) continue;
            double d = o.distanceToSqr(p);
            if (d < bd) { bd = d; best = o; }
        }
        if (best == null) return 0;
        Direction right = head.getCounterClockWise();
        Vec3 dv = best.position().subtract(p.position());
        double side = dv.x * right.getStepX() + dv.z * right.getStepZ();
        return side >= 0 ? 1 : -1;
    }
}
