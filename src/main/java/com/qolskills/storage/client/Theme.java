package com.qolskills.storage.client;

import com.qolskills.client.HudConfig;
import net.minecraft.client.gui.GuiGraphics;

/** Estilos de la terminal / estación: vanilla, modern y create (claro y oscuro, en latón y madera). */
public enum Theme {
    VANILLA(0xFFC6C6C6, 0xFFFFFFFF, 0xFF555555, 0xFF000000, 0xFF8B8B8B, 0xFF373737, 0xFFFFFFFF, 0xFF3F3F3F, 0xFF5E5E5E, 0x50FFFFFF, 0xFF3C6CD0, true),
    MODERN(0xF21C1C22, 0, 0, 0x30FFFFFF, 0x70000000, 0, 0, 0xFFE8E8E8, 0xFF9A9AA0, 0x22FFFFFF, 0xFF7C8CFF, false),
    CREATE_LIGHT(0xFFE3D6B5, 0xFFF6EDD6, 0xFF9C8459, 0xFF4E3B24, 0xFFCDBA8F, 0xFF8D7650, 0xFFF2E6C8, 0xFF4A3520, 0xFF7A6244, 0x40FFFFFF, 0xFFB5852E, true),
    CREATE_DARK(0xFF2D2621, 0xFF4A3F35, 0xFF17130F, 0xFF0B0907, 0xFF1F1A16, 0xFF110E0B, 0xFF3D342B, 0xFFEBDDBE, 0xFFA8946E, 0x26FFE0A0, 0xFFD9A441, true);

    public final int panel, light, dark, border, well, wellDark, wellLight, text, dim, hover, accent;
    public final boolean bevel;

    Theme(int panel, int light, int dark, int border, int well, int wellDark, int wellLight, int text, int dim, int hover, int accent, boolean bevel) {
        this.panel = panel; this.light = light; this.dark = dark; this.border = border; this.well = well; this.wellDark = wellDark;
        this.wellLight = wellLight; this.text = text; this.dim = dim; this.hover = hover; this.accent = accent; this.bevel = bevel;
    }

    public static Theme current() {
        try { return valueOf(HudConfig.storageStyle().trim().toUpperCase(java.util.Locale.ROOT)); } catch (Exception e) { return MODERN; }
    }

    public static void cycle() { HudConfig.setStorageStyle(values()[(current().ordinal() + 1) % values().length].name()); }

    public String key() { return "qolskills.storage.style." + name().toLowerCase(java.util.Locale.ROOT); }

    /** Panel de fondo. */
    public void panel(GuiGraphics g, int x, int y, int w, int h) {
        if (!bevel) {
            g.fill(x, y, x + w, y + h, panel);
            g.renderOutline(x, y, w, h, border);
            return;
        }
        // borde de 1 px con esquinas recortadas, como los inventarios de vanilla
        g.fill(x + 1, y, x + w - 1, y + h, border);
        g.fill(x, y + 1, x + w, y + h - 1, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, panel);
        g.fill(x + 1, y + 1, x + w - 2, y + 3, light);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, light);
        g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, dark);
        g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, dark);
        g.fill(x + 1, y + 1, x + 2, y + 2, panel);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, panel);
    }

    /** Hueco hundido (slot, lista, buscador). */
    public void well(GuiGraphics g, int x, int y, int w, int h) {
        if (!bevel) {
            g.fill(x, y, x + w, y + h, well);
            return;
        }
        g.fill(x, y, x + w, y + h, well);
        g.fill(x, y, x + w - 1, y + 1, wellDark);
        g.fill(x, y, x + 1, y + h - 1, wellDark);
        g.fill(x + 1, y + h - 1, x + w, y + h, wellLight);
        g.fill(x + w - 1, y + 1, x + w, y + h, wellLight);
    }

    /** Slot de 18x18 cuyo objeto va en (x, y). */
    public void slot(GuiGraphics g, int x, int y) { well(g, x - 1, y - 1, 18, 18); }

    /** Botoncito de texto. */
    public void button(GuiGraphics g, net.minecraft.client.gui.Font f, String s, int x, int y, int w, int h, boolean hov) {
        if (bevel) {
            g.fill(x, y, x + w, y + h, border);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hov ? mix(panel, 0xFFFFFFFF, 0.25f) : panel);
            g.fill(x + 1, y + 1, x + w - 1, y + 2, light);
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, dark);
        } else {
            g.fill(x, y, x + w, y + h, hov ? 0x40FFFFFF : 0x20FFFFFF);
            g.fill(x, y + h - 1, x + w, y + h, 0x40FFFFFF);
        }
        g.drawString(f, s, x + (w - f.width(s)) / 2, y + (h - 8) / 2 + (bevel ? 0 : 0), text, false);
    }

    static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bb = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (a & 0xFF000000) | (r << 16) | (gg << 8) | bb;
    }
}
