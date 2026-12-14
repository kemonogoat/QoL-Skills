package com.qolskills.client;

import com.qolskills.mixin.ChatScreenAccessor;
import com.qolskills.social.Emojis;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * Autocompletado de emojis en el chat: al escribir ":" y algo más salen hasta 10 sugerencias con el emoji al lado.
 * Flechas para moverse, Tab / Enter / clic para elegir, Esc para cerrar.
 */
public final class EmojiComplete {
    private static final int MAX = 10, ROW = 11;
    private static List<Map.Entry<String, Integer>> list = List.of();
    private static int sel, start = -1;
    private static String lastKey = "";
    private static boolean closed;

    private EmojiComplete() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) -> { if (e.getScreen() instanceof ChatScreen s) render(s, e.getGuiGraphics(), e.getMouseX(), e.getMouseY()); });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> { if (e.getScreen() instanceof ChatScreen s && key(s, e.getKeyCode())) e.setCanceled(true); });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> { if (e.getScreen() instanceof ChatScreen s && click(s, e.getMouseX(), e.getMouseY())) e.setCanceled(true); });
    }

    private static EditBox input(ChatScreen s) { return ((ChatScreenAccessor) s).qolskills$input(); }

    /** Recalcula las sugerencias según lo que hay justo antes del cursor. */
    private static void update(ChatScreen s) {
        EditBox in = input(s);
        String v = in.getValue();
        int cur = Math.min(in.getCursorPosition(), v.length());
        int i = cur - 1;
        while (i >= 0 && (Character.isLetterOrDigit(v.charAt(i)) || "_+-".indexOf(v.charAt(i)) >= 0)) i--;
        String key = v + "|" + cur;
        if (key.equals(lastKey)) return;
        lastKey = key;
        if (i < 0 || v.charAt(i) != ':' || cur - i - 1 < 1 || (i > 0 && v.charAt(i - 1) != ' ' && v.charAt(i - 1) != ':' && !Character.isWhitespace(v.charAt(i - 1)) && i > 0 && Character.isLetterOrDigit(v.charAt(i - 1)))) {
            list = List.of();
            start = -1;
            closed = false;
            return;
        }
        String q = v.substring(i + 1, cur).toLowerCase(java.util.Locale.ROOT);
        if (start != i) closed = false;
        start = i;
        list = Emojis.search(q, MAX);
        sel = Math.min(sel, Math.max(0, list.size() - 1));
    }

    private static boolean open() { return !closed && start >= 0 && !list.isEmpty(); }

    private static int boxW() {
        var f = Minecraft.getInstance().font;
        int w = 60;
        for (var e : list) w = Math.max(w, f.width(":" + e.getKey() + ":") + 20);
        return w;
    }

    private static int bx(ChatScreen s) { return 4; }

    private static int by(ChatScreen s) { return s.height - 16 - list.size() * ROW - 2; }

    private static void render(ChatScreen s, GuiGraphics g, int mx, int my) {
        update(s);
        if (!open()) return;
        var f = Minecraft.getInstance().font;
        int x = bx(s), y = by(s), w = boxW(), h = list.size() * ROW + 2;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(x, y, x + w, y + h, 0xE0101014);
        g.renderOutline(x, y, w, h, 0x60FFFFFF);
        for (int i = 0; i < list.size(); i++) {
            var e = list.get(i);
            int ry = y + 1 + i * ROW;
            boolean hov = Ui.in(mx, my, x, ry, w, ROW);
            if (i == sel || hov) g.fill(x + 1, ry, x + w - 1, ry + ROW, i == sel ? 0x704A6CFF : 0x30FFFFFF);
            g.drawString(f, Emojis.glyph(e.getValue()), x + 4, ry + 2, 0xFFFFFFFF, false);
            g.drawString(f, ":" + e.getKey() + ":", x + 16, ry + 2, i == sel ? 0xFFFFFFFF : 0xFFC8C8D0, false);
        }
        g.pose().popPose();
    }

    private static void accept(ChatScreen s, int i) {
        EditBox in = input(s);
        String v = in.getValue();
        int cur = Math.min(in.getCursorPosition(), v.length());
        if (start < 0 || start >= cur) return;
        String ins = ":" + list.get(i).getKey() + ": ";
        String nv = v.substring(0, start) + ins + v.substring(cur);
        if (nv.length() > 256) return;
        in.setValue(nv);
        in.setCursorPosition(start + ins.length());
        in.setHighlightPos(start + ins.length());
        list = List.of();
        start = -1;
        lastKey = "";
    }

    private static boolean key(ChatScreen s, int k) {
        update(s);
        if (!open()) return false;
        switch (k) {
            case GLFW.GLFW_KEY_UP -> { sel = Math.floorMod(sel - 1, list.size()); return true; }
            case GLFW.GLFW_KEY_DOWN -> { sel = Math.floorMod(sel + 1, list.size()); return true; }
            case GLFW.GLFW_KEY_TAB, GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> { accept(s, sel); return true; }
            case GLFW.GLFW_KEY_ESCAPE -> { closed = true; return true; }
            default -> { return false; }
        }
    }

    private static boolean click(ChatScreen s, double mx, double my) {
        if (!open()) return false;
        int x = bx(s), y = by(s), w = boxW();
        for (int i = 0; i < list.size(); i++)
            if (Ui.in(mx, my, x, y + 1 + i * ROW, w, ROW)) { accept(s, i); return true; }
        return false;
    }
}
