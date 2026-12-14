package com.qolskills.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.qolskills.Net;
import com.qolskills.QolSkills;
import com.qolskills.gear.Flashlights;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Cliente de los objetos:
 * - Haz de la linterna: un cono de luz suave (aditivo) que todos ven, intenso cerca y que se apaga a los 10 bloques,
 *   con un círculo de luz donde choca. (La luz real sobre los bloques la ponen los bloques de luz del servidor.)
 * - Pulso del cristal corazón: corazones brillantes que salen hacia la dirección del jugador vinculado.
 */
public final class GearClient {
    private static final ResourceLocation HEART = QolSkills.id("textures/misc/heart_pulse.png");
    private record Pulse(Vec3 dir, long born) {}
    private static final List<Pulse> PULSES = new ArrayList<>();

    private GearClient() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(GearClient::render);
    }

    public static void pulse(Net.HeartPulse m) {
        var lv = Minecraft.getInstance().level;
        if (lv != null) PULSES.add(new Pulse(new Vec3(m.dx(), m.dy(), m.dz()), lv.getGameTime()));
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();

        // ---- haces de linterna
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        for (Player p : mc.level.players()) {
            if (p.distanceToSqr(cam) > 96 * 96) continue;
            boolean[] belt = {false};
            if (Flashlights.active(p, belt).isEmpty()) continue;
            Vec3[] r = Flashlights.ray(p, belt[0], pt);
            Vec3 from = r[0], dir = r[1];
            var hit = mc.level.clip(new ClipContext(from, from.add(dir.scale(Flashlights.RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            double len = hit.getType() == HitResult.Type.MISS ? Flashlights.RANGE : hit.getLocation().distanceTo(from);
            cone(vc, m, from, dir, len, p == mc.player && !belt[0] && mc.options.getCameraType().isFirstPerson());
        }
        buffers.endBatch(RenderType.lightning());

        // ---- pulsos de corazones
        if (!PULSES.isEmpty()) {
            long now = mc.level.getGameTime();
            PULSES.removeIf(pl -> now - pl.born > 50);
            VertexConsumer hc = buffers.getBuffer(RenderType.entityTranslucentEmissive(HEART));
            Vec3 eye = mc.player.getEyePosition(pt);
            var rot = e.getCamera().rotation();
            for (Pulse pl : PULSES) {
                float age = now - pl.born + pt;
                for (int i = 0; i < 6; i++) {
                    float t = (age - i * 4) / 28f;
                    if (t <= 0 || t >= 1) continue;
                    float a = (float) Math.sin(Math.PI * t), size = 0.18f + 0.22f * a;
                    Vec3 c = eye.add(pl.dir.scale(1.6 + t * 9)).add(0, Math.sin(t * Math.PI * 2 + i) * 0.12 - 0.15, 0);
                    int col = ((int) (a * 235) << 24) | 0xFFFFFF;
                    quad(hc, m, rot, c, size * 1.6f, ((int) (a * 90) << 24) | 0xFF60B0);   // glow
                    quad(hc, m, rot, c, size, col);
                }
            }
            buffers.endBatch(RenderType.entityTranslucentEmissive(HEART));
        }
        ps.popPose();
    }

    private static void v(VertexConsumer vc, Matrix4f m, Vec3 p, int argb) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(argb);
    }

    /** Cono de luz en anillos; cada cara dos veces (las dos caras visibles). */
    private static void cone(VertexConsumer vc, Matrix4f m, Vec3 from, Vec3 dir, double len, boolean firstPerson) {
        Vec3 up = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = dir.cross(up).normalize(), w = u.cross(dir).normalize();
        int segs = 14, rings = 7;
        double start = firstPerson ? 0.9 : 0.15;
        for (int k = 0; k < rings; k++) {
            double d0 = start + (len - start) * k / rings, d1 = start + (len - start) * (k + 1) / rings;
            double r0 = 0.06 + d0 * 0.2, r1 = 0.06 + d1 * 0.2;
            int a0 = alpha(d0), a1 = alpha(d1);
            int c0 = (a0 << 24) | 0xFFF1C8, c1 = (a1 << 24) | 0xFFF1C8;
            for (int s = 0; s < segs; s++) {
                double t0 = Math.PI * 2 * s / segs, t1 = Math.PI * 2 * (s + 1) / segs;
                Vec3 o0 = u.scale(Math.cos(t0)).add(w.scale(Math.sin(t0))), o1 = u.scale(Math.cos(t1)).add(w.scale(Math.sin(t1)));
                Vec3 p00 = from.add(dir.scale(d0)).add(o0.scale(r0)), p01 = from.add(dir.scale(d0)).add(o1.scale(r0));
                Vec3 p10 = from.add(dir.scale(d1)).add(o0.scale(r1)), p11 = from.add(dir.scale(d1)).add(o1.scale(r1));
                v(vc, m, p00, c0); v(vc, m, p10, c1); v(vc, m, p11, c1); v(vc, m, p01, c0);
                v(vc, m, p01, c0); v(vc, m, p11, c1); v(vc, m, p10, c1); v(vc, m, p00, c0);
            }
        }
        // círculo de luz donde choca (si choca antes de apagarse)
        if (len < Flashlights.RANGE - 0.3) {
            Vec3 c = from.add(dir.scale(len - 0.05));
            double r = 0.06 + len * 0.2;
            int ac = (int) (alpha(len - 0.5) * 1.6), cc = (Math.min(255, ac) << 24) | 0xFFF1C8;
            for (int s = 0; s < segs; s++) {
                double t0 = Math.PI * 2 * s / segs, t1 = Math.PI * 2 * (s + 1) / segs;
                Vec3 q0 = c.add(u.scale(Math.cos(t0) * r)).add(w.scale(Math.sin(t0) * r)), q1 = c.add(u.scale(Math.cos(t1) * r)).add(w.scale(Math.sin(t1) * r));
                v(vc, m, c, cc); v(vc, m, q0, cc & 0x00FFFFFF); v(vc, m, q1, cc & 0x00FFFFFF); v(vc, m, c, cc);
                v(vc, m, c, cc); v(vc, m, q1, cc & 0x00FFFFFF); v(vc, m, q0, cc & 0x00FFFFFF); v(vc, m, c, cc);
            }
        }
    }

    private static int alpha(double d) { return (int) (60 * Math.pow(Math.max(0, 1 - d / Flashlights.RANGE), 1.4)); }

    /** Cuadrado que mira a la cámara. */
    private static void quad(VertexConsumer vc, Matrix4f m, org.joml.Quaternionf rot, Vec3 c, float s, int argb) {
        Vector3f[] cs = {new Vector3f(-s, -s, 0), new Vector3f(-s, s, 0), new Vector3f(s, s, 0), new Vector3f(s, -s, 0)};
        float[][] uv = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};
        for (int i = 0; i < 4; i++) {
            Vector3f q = rot.transform(cs[i]);
            vc.addVertex(m, (float) c.x + q.x, (float) c.y + q.y, (float) c.z + q.z).setColor(argb).setUv(uv[i][0], uv[i][1])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        }
    }
}
