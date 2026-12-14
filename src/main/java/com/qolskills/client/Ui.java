package com.qolskills.client;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Controles modernos (mismo estilo que Hordes Unleashed): cajitas oscuras translúcidas con línea abajo. */
public final class Ui {
    public static final int BG = 0xB0101014, PANEL = 0x70000000, CARD = 0x88141418, FIELD = 0xC0000000,
            LINE = 0x40FFFFFF, HOVER = 0x30FFFFFF, TEXT = 0xFFE8E8E8, DIM = 0xFF9A9AA0, ACCENT = 0xFFE04848,
            GOOD = 0xFF5BD46B, BAD = 0xFFFF5A5A, BLUE = 0xFF7C8CFF, YELLOW = 0xFFE8C840;

    private Ui() {}

    /** Caja con borde fino y título opcional. */
    public static void card(GuiGraphics g, int x, int y, int w, int h, Component title) {
        g.fill(x, y, x + w, y + h, CARD);
        g.renderOutline(x, y, w, h, 0x30FFFFFF);
        if (title != null) {
            var font = Minecraft.getInstance().font;
            g.drawString(font, title, x + 6, y + 5, 0xFFB8C0FF, false);
            g.fill(x + 4, y + 15, x + w - 4, y + 16, 0x607C8CFF);
        }
    }

    public static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    /** Botón plano. */
    public static class Btn extends AbstractButton {
        private final Runnable action;
        private final Supplier<Component> label;
        public int color = 0;   // 0 = normal; si no, color de fondo (p. ej. rojo para acciones peligrosas)

        public Btn(int x, int y, int w, int h, Supplier<Component> label, Runnable action) {
            super(x, y, w, h, label.get());
            this.label = label;
            this.action = action;
        }

        public Btn(int x, int y, int w, int h, Component label, Runnable action) { this(x, y, w, h, () -> label, action); }

        public Btn danger() { color = 0xC0962828; return this; }

        public Btn good() { color = 0xC0287A38; return this; }

        @Override public void onPress() { action.run(); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            setMessage(label.get());
            boolean hov = active && isHoveredOrFocused();
            int bg = !active ? 0x40000000 : color != 0 ? (hov ? brighten(color) : color) : hov ? 0xC0303848 : 0xA0202028;
            g.fill(getX(), getY(), getX() + width, getY() + height, bg);
            g.fill(getX(), getY() + height - 1, getX() + width, getY() + height, active ? LINE : 0x20FFFFFF);
            var font = Minecraft.getInstance().font;
            g.drawCenteredString(font, font.substrByWidth(getMessage(), width - 4).getString(), getX() + width / 2, getY() + (height - 8) / 2,
                    active ? TEXT : 0xFF55555C);
        }

        private static int brighten(int c) {
            int a = c >>> 24, r = Math.min(255, ((c >> 16) & 255) + 40), gg = Math.min(255, ((c >> 8) & 255) + 40), b = Math.min(255, (c & 255) + 40);
            return (Math.max(a, 0xF0) << 24) | (r << 16) | (gg << 8) | b;
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput n) { defaultButtonNarrationText(n); }
    }

    /** Interruptor con texto a la izquierda y pastilla verde/gris a la derecha. */
    public static class Toggle extends AbstractButton {
        private final Supplier<Boolean> get;
        private final Consumer<Boolean> set;

        public Toggle(int x, int y, int w, int h, Component label, Supplier<Boolean> get, Consumer<Boolean> set) {
            super(x, y, w, h, label);
            this.get = get;
            this.set = set;
        }

        @Override public void onPress() { set.accept(!get.get()); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean on = get.get(), hov = isHoveredOrFocused();
            g.fill(getX(), getY(), getX() + width, getY() + height, hov ? 0x60283060 : 0x30000000);
            var font = Minecraft.getInstance().font;
            g.drawString(font, font.substrByWidth(getMessage(), width - 30).getString(), getX() + 5, getY() + (height - 8) / 2, TEXT, false);
            int sw = 18, sh = 9, sx = getX() + width - sw - 5, sy = getY() + (height - sh) / 2;
            g.fill(sx, sy, sx + sw, sy + sh, on ? 0xFF2E8B3E : 0xFF3A3A44);
            int kx = on ? sx + sw - sh : sx;
            g.fill(kx + 1, sy + 1, kx + sh - 1, sy + sh - 1, on ? 0xFFE8FFE8 : 0xFFA0A0A8);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput n) { defaultButtonNarrationText(n); }
    }

    /** Selector "< valor >" que cambia al hacer clic (izq. avanza, der. retrocede). */
    public static class Cycle extends AbstractButton {
        private final Supplier<Component> value;
        private final Consumer<Integer> step;

        public Cycle(int x, int y, int w, int h, Component label, Supplier<Component> value, Consumer<Integer> step) {
            super(x, y, w, h, label);
            this.value = value;
            this.step = step;
        }

        @Override public void onPress() { step.accept(1); }

        @Override
        public boolean mouseClicked(double mx, double my, int b) {
            if (b == 1 && active && visible && isMouseOver(mx, my)) { step.accept(-1); playDownSound(Minecraft.getInstance().getSoundManager()); return true; }
            return super.mouseClicked(mx, my, b);
        }

        @Override
        protected boolean isValidClickButton(int b) { return b == 0 || b == 1; }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean hov = isHoveredOrFocused();
            g.fill(getX(), getY(), getX() + width, getY() + height, hov ? 0x60283060 : 0x30000000);
            var font = Minecraft.getInstance().font;
            int ty = getY() + (height - 8) / 2;
            g.drawString(font, getMessage(), getX() + 5, ty, TEXT, false);
            String v = "‹ " + value.get().getString() + " ›";
            g.drawString(font, v, getX() + width - 5 - font.width(v), ty, 0xFFB8C0FF, false);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput n) { defaultButtonNarrationText(n); }
    }

    /** Campo de texto sin el borde de Minecraft. */
    public static EditBox field(int x, int y, int w, int h, Component hint) {
        EditBox e = new EditBox(Minecraft.getInstance().font, x + 4, y + (h - 8) / 2, w - 8, 8, hint) {
            @Override
            public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
                g.fill(x, y, x + w, y + h, FIELD);
                g.fill(x, y + h - 1, x + w, y + h, isFocused() ? 0xFF7C8CFF : LINE);
                super.renderWidget(g, mx, my, pt);
            }
        };
        e.setBordered(false);
        e.setHint(hint.copy().withColor(0xFF66666C));
        return e;
    }
}
