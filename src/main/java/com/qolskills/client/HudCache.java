package com.qolskills.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/**
 * HUD en modo barras a FPS limitados (como Exordium): se dibuja en una textura propia como mucho N veces por segundo
 * y el resto de frames solo se copia esa textura (1 quad). Se ve igual, cuesta casi nada.
 */
public final class HudCache {
    public static volatile boolean capturing;
    private static TextureTarget fb;
    private static long last;
    private static int lastSlot = -1, lastW, lastH;

    private HudCache() {}

    /** Pinta lo que haga `draw` con caché (fps > 0) o directo. */
    static void render(GuiGraphics g, int fps, Runnable draw) {
        Minecraft mc = Minecraft.getInstance();
        if (fps <= 0) { draw.run(); return; }
        int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
        long now = Util.getMillis();
        int slot = mc.player == null ? -1 : mc.player.getInventory().selected;
        boolean stale = fb == null || w != lastW || h != lastH || slot != lastSlot || now - last >= 1000 / fps;
        if (stale) {
            try {
                if (fb == null) {
                    fb = new TextureTarget(w, h, true, Minecraft.ON_OSX);
                    fb.setClearColor(0, 0, 0, 0);
                } else if (w != lastW || h != lastH) fb.resize(w, h, Minecraft.ON_OSX);
                lastW = w; lastH = h; lastSlot = slot; last = now;
                g.flush();
                fb.setClearColor(0, 0, 0, 0);
                fb.clear(Minecraft.ON_OSX);
                fb.bindWrite(false);
                capturing = true;
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                try {
                    draw.run();
                    g.flush();
                } finally {
                    capturing = false;
                    RenderSystem.defaultBlendFunc();
                    mc.getMainRenderTarget().bindWrite(false);
                }
            } catch (Throwable t) {
                capturing = false;
                mc.getMainRenderTarget().bindWrite(false);
                com.qolskills.QolSkills.LOG.warn("HUD: caché desactivada ({})", t.toString());
                HudConfig.setFps(0);
                draw.run();
                return;
            }
        }
        // copiar la textura (premultiplicada) a la pantalla
        float gw = g.guiWidth(), gh = g.guiHeight();
        RenderSystem.enableBlend();
        GlStateManager._blendFuncSeparate(1, 0x0303, 1, 0x0303);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, fb.getColorTextureId());
        RenderSystem.setShaderColor(1, 1, 1, 1);
        Matrix4f m = g.pose().last().pose();
        var b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.addVertex(m, 0, gh, 0).setUv(0, 0);
        b.addVertex(m, gw, gh, 0).setUv(1, 0);
        b.addVertex(m, gw, 0, 0).setUv(1, 1);
        b.addVertex(m, 0, 0, 0).setUv(0, 1);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.defaultBlendFunc();
    }
}
