package com.qolskills.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.qolskills.Net;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Efectos del dash:
 * - Tier I-III: partículas blancas de movimiento y una ráfaga de viento.
 * - Tier IV (inmune): además una estela de "afterimages" (copias translúcidas y brillantes del jugador que se desvanecen).
 */
public final class DashFx {
    private record Active(Player p, int tier, float dx, float dz, int[] left) {}
    private record Ghost(Player p, double x, double y, double z, float yaw, long born) {}

    private static final List<Active> ACTIVE = new ArrayList<>();
    private static final List<Ghost> GHOSTS = new ArrayList<>();
    private static final int GHOST_LIFE = 12;
    private static long ticks;

    private DashFx() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DashFx::tick);
        NeoForge.EVENT_BUS.addListener(DashFx::render);
    }

    /** Dash propio (o recibido de otro jugador). */
    public static void start(Player p, int tier, float dx, float dz) {
        ACTIVE.add(new Active(p, tier, dx, dz, new int[]{Stamina.DASH_TIME}));
        var lv = p.level();
        p.playSound(tier >= 4 ? SoundEvents.BREEZE_WIND_CHARGE_BURST.value() : SoundEvents.BREEZE_JUMP, 0.5f, tier >= 4 ? 1.6f : 1.3f);
        lv.addParticle(ParticleTypes.SMALL_GUST, p.getX(), p.getY() + 0.9, p.getZ(), 0, 0, 0);
    }

    public static void remote(Net.DashFx m) {
        var lv = Minecraft.getInstance().level;
        if (lv != null && lv.getEntity(m.entity()) instanceof Player p) start(p, m.tier(), m.dx(), m.dz());
    }

    private static void tick(ClientTickEvent.Post e) {
        if (Minecraft.getInstance().isPaused()) return;
        ticks++;
        for (Iterator<Active> it = ACTIVE.iterator(); it.hasNext(); ) {
            Active a = it.next();
            Player p = a.p;
            if (p.isRemoved() || a.left[0]-- <= 0) { it.remove(); continue; }
            var lv = p.level();
            var r = p.getRandom();
            for (int i = 0; i < 3; i++)   // estela blanca hacia atrás
                lv.addParticle(ParticleTypes.CLOUD, p.getX() + (r.nextDouble() - 0.5) * 0.6, p.getY() + 0.2 + r.nextDouble() * 1.5,
                        p.getZ() + (r.nextDouble() - 0.5) * 0.6, -a.dx * 0.15, 0.01, -a.dz * 0.15);
            if (a.left[0] % 3 == 0)
                lv.addParticle(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1, p.getZ(), -a.dx * 0.3, 0, -a.dz * 0.3);
            if (a.tier >= 4) {
                GHOSTS.add(new Ghost(p, p.getX(), p.getY(), p.getZ(), p.yBodyRot, ticks));
                lv.addParticle(ParticleTypes.END_ROD, p.getX() + (r.nextDouble() - 0.5) * 0.8, p.getY() + r.nextDouble() * 1.8,
                        p.getZ() + (r.nextDouble() - 0.5) * 0.8, -a.dx * 0.05, 0.02, -a.dz * 0.05);
            }
        }
        GHOSTS.removeIf(g -> ticks - g.born > GHOST_LIFE || g.p.isRemoved());
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || GHOSTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Ghost g : GHOSTS) {
            if (!(g.p instanceof AbstractClientPlayer cp)) continue;
            if (cp == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            if (!(mc.getEntityRenderDispatcher().getRenderer(cp) instanceof LivingEntityRenderer<?, ?> lr)) continue;
            @SuppressWarnings("unchecked")
            var r = (LivingEntityRenderer<AbstractClientPlayer, ?>) lr;
            float age = (ticks - g.born + pt) / GHOST_LIFE;
            if (age >= 1) continue;
            int a = (int) (150 * (1 - age));
            int col = (a << 24) | 0x66E8FF;
            ps.pushPose();
            ps.translate(g.x - cam.x, g.y - cam.y, g.z - cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(180f - g.yaw));
            ps.scale(-1f, -1f, 1f);
            ps.scale(0.9375f, 0.9375f, 0.9375f);
            ps.translate(0f, -1.501f, 0f);
            var vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(r.getTextureLocation(cp)));
            r.getModel().renderToBuffer(ps, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, col);
            ps.popPose();
        }
        buffers.endBatch();
    }
}
