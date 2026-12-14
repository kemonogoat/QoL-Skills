package com.qolskills.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;

/**
 * Selector de color compacto: cuadro saturación/brillo + barra de tono + fila de colores rápidos.
 * Llama a onCommit al soltar el ratón o al pulsar un color rápido.
 */
public class ColorPick extends AbstractWidget {
    public static final int SV = 58, BAR = 8, W = SV + 4 + BAR, H = SV + 4 + 2 * 9;
    private static final int[] QUICK = {0xFFFFFF, 0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x55FFFF, 0x5577FF, 0xFF55FF,
            0xAA0000, 0xC06000, 0x00AA00, 0x00AAAA, 0x0000AA, 0xAA00AA, 0x8A5CF5, 0x555555};
    private float h, s = 1, v = 1;
    private int drag = -1;
    private final IntConsumer onCommit;

    public ColorPick(int x, int y, int rgb, IntConsumer onCommit) {
        super(x, y, W, H, Component.empty());
        this.onCommit = onCommit;
        set(rgb);
    }

    public void set(int rgb) {
        float[] hsv = java.awt.Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, null);
        h = Math.min(0.999f, hsv[0]); s = hsv[1]; v = hsv[2];
    }

    public int rgb() { return Mth.hsvToRgb(h, s, v) & 0xFFFFFF; }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        int x = getX(), y = getY();
        for (int i = 0; i < SV; i++) g.fillGradient(x + i, y, x + i + 1, y + SV, 0xFF000000 | Mth.hsvToRgb(h, i / (float) (SV - 1), 1f), 0xFF000000);
        int cx = x + Math.round(s * (SV - 1)), cy = y + Math.round((1 - v) * (SV - 1));
        g.renderOutline(cx - 2, cy - 2, 5, 5, v > 0.6f ? 0xFF000000 : 0xFFFFFFFF);
        int hx = x + SV + 4;
        for (int i = 0; i < SV; i++) g.fill(hx, y + i, hx + BAR, y + i + 1, 0xFF000000 | Mth.hsvToRgb(i / (float) SV, 1f, 1f));
        int hy = y + Math.round(h * (SV - 1));
        g.renderOutline(hx - 1, hy - 1, BAR + 2, 3, 0xFFFFFFFF);
        int qy = y + SV + 4, cw = W / 8;
        for (int i = 0; i < QUICK.length; i++) {
            int qx = x + (i % 8) * cw, yy = qy + (i / 8) * 9;
            g.fill(qx, yy, qx + cw - 1, yy + 8, 0xFF000000 | QUICK[i]);
            if (Ui.in(mx, my, qx, yy, cw - 1, 8)) g.renderOutline(qx - 1, yy - 1, cw + 1, 10, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (b != 0 || !active || !visible) return false;
        int x = getX(), y = getY(), hx = x + SV + 4, qy = y + SV + 4, cw = W / 8;
        drag = Ui.in(mx, my, x, y, SV, SV) ? 0 : Ui.in(mx, my, hx, y, BAR, SV) ? 1 : -1;
        if (drag >= 0) { move(mx, my); return true; }
        for (int i = 0; i < QUICK.length; i++) {
            int qx = x + (i % 8) * cw, yy = qy + (i / 8) * 9;
            if (Ui.in(mx, my, qx, yy, cw - 1, 8)) { set(QUICK[i]); onCommit.accept(rgb()); return true; }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (drag < 0) return false;
        move(mx, my);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        if (drag < 0) return false;
        drag = -1;
        onCommit.accept(rgb());
        return true;
    }

    private void move(double mx, double my) {
        float fx = Mth.clamp((float) (mx - getX()) / (SV - 1), 0, 1), fy = Mth.clamp((float) (my - getY()) / (SV - 1), 0, 1);
        if (drag == 0) { s = fx; v = 1 - fy; } else h = Math.min(0.999f, fy);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput n) {}

    /** Panel con título detrás del selector. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, Component title) {
        g.fill(x, y, x + w, y + h, 0xE0141418);
        g.renderOutline(x, y, w, h, 0x50FFFFFF);
        g.drawString(Minecraft.getInstance().font, title, x + 5, y + 5, 0xFFB8C0FF, false);
    }
}
