package com.qolskills.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.util.Mth;

/** Estilo moderno (el de Ui) para los botones y deslizadores vanilla de las pantallas de opciones de Minecraft. */
public final class Modern {
    private Modern() {}

    /** ¿Estamos en una pantalla de opciones de Minecraft (o en la de paquetes / el editor de sonidos)? */
    public static boolean active() {
        Screen s = Minecraft.getInstance().screen;
        return s instanceof OptionsScreen || s instanceof OptionsSubScreen || s instanceof PackSelectionScreen || s instanceof SoundEditorScreen;
    }

    public static void button(GuiGraphics g, AbstractWidget w) {
        int x = w.getX(), y = w.getY(), x2 = x + w.getWidth(), y2 = y + w.getHeight();
        boolean hov = w.active && w.isHoveredOrFocused();
        g.fill(x, y, x2, y2, !w.active ? 0x50000000 : hov ? 0xC0303848 : 0xA0202028);
        g.fill(x, y2 - 1, x2, y2, !w.active ? 0x20FFFFFF : hov ? 0xFF7C8CFF : Ui.LINE);
        text(g, w, w.active ? Ui.TEXT : 0xFF6A6A72);
    }

    public static void slider(GuiGraphics g, AbstractWidget w, double value) {
        int x = w.getX(), y = w.getY(), x2 = x + w.getWidth(), y2 = y + w.getHeight();
        boolean hov = w.active && w.isHoveredOrFocused();
        g.fill(x, y, x2, y2, !w.active ? 0x50000000 : hov ? 0xB0262C3A : 0xA0202028);
        int fx = x + (int) Math.round((w.getWidth() - 2) * Mth.clamp(value, 0, 1)) + 1;
        g.fill(x + 1, y2 - 3, fx, y2 - 1, w.active ? 0xC07C8CFF : 0x607C8CFF);   // relleno abajo
        g.fill(fx - 2, y + 2, fx + 2, y2 - 1, w.active ? (hov ? 0xFFFFFFFF : 0xFFC8CCE0) : 0xFF6A6A72);   // tirador
        text(g, w, w.active ? Ui.TEXT : 0xFF6A6A72);
    }

    private static void text(GuiGraphics g, AbstractWidget w, int col) {
        var font = Minecraft.getInstance().font;
        String s = font.substrByWidth(w.getMessage(), w.getWidth() - 6).getString();
        g.drawCenteredString(font, s, w.getX() + w.getWidth() / 2, w.getY() + (w.getHeight() - 8) / 2, col);
    }
}
