package com.qolskills.client;

import com.qolskills.Net;
import com.qolskills.gear.Canvas;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Shift + clic derecho en un cuadro: tamaño, ajuste, filtro, marco, irrompible e imagen/GIF del portapapeles. Panel a la
 * izquierda y el resto de la pantalla totalmente transparente (sin desenfoque) para ir viendo cómo queda.
 */
public class CanvasScreen extends Screen {
    /** Orden de los filtros al ir pasando: original, 8, 16, 32, 64, 128, 256. */
    private static final int[] ORDER = {0, 3, 1, 2, 4, 5, 6};
    private final Canvas canvas;
    private int w, h, filter, fit, frame;
    private boolean framed, lock;
    private Component status = Component.empty();
    private boolean busy;
    private static final int PW = 196;
    private Ui.Btn[] wButtons = new Ui.Btn[0], hButtons = new Ui.Btn[0];
    private ColorPick pick;
    private int panelH;

    CanvasScreen(Canvas c) {
        super(Component.translatable("item.qolskills.canvas"));
        canvas = c;
        w = c.w();
        h = c.h();
        filter = c.filter();
        fit = c.fit();
        framed = c.frame() >= 0;
        frame = framed ? c.frame() : Canvas.DEFAULT_FRAME;
        lock = c.locked();
    }

    private void send() {
        int style = (frame & 0xFFFFFF) | (framed ? 0 : 1 << 24) | (lock ? 1 << 25 : 0);
        PacketDistributor.sendToServer(new Net.CanvasEdit(canvas.getId(), w, h, filter, fit, style));
    }

    private int px() { return 10; }

    private int py() { return Math.max(6, height / 2 - panelH / 2); }

    @Override
    protected void init() {
        panelH = 22 + 18 + 20 + 16 + 20 + 18 + 18 + (framed ? ColorPick.H + 6 : 0) + 22 + 30 + 20;
        int x = px() + 6, y = py() + 22, iw = PW - 12;
        var wm = new Ui.Btn(x, y, 16, 14, Component.literal("-"), () -> { w = Math.max(1, canvas.w() - 1); h = canvas.h(); send(); });
        var wp = new Ui.Btn(x + iw - 16, y, 16, 14, Component.literal("+"), () -> { w = Math.min(Canvas.MAX, canvas.w() + 1); h = canvas.h(); send(); });
        addRenderableWidget(wm);
        addRenderableWidget(wp);
        wButtons = new Ui.Btn[]{wm, wp};
        y += 18;
        var hm = new Ui.Btn(x, y, 16, 14, Component.literal("-"), () -> { h = Math.max(1, canvas.h() - 1); w = canvas.w(); send(); });
        var hp = new Ui.Btn(x + iw - 16, y, 16, 14, Component.literal("+"), () -> { h = Math.min(Canvas.MAX, canvas.h() + 1); w = canvas.w(); send(); });
        addRenderableWidget(hm);
        addRenderableWidget(hp);
        hButtons = new Ui.Btn[]{hm, hp};
        y += 20;
        addRenderableWidget(new Ui.Cycle(x, y, iw, 14, Component.translatable("qolskills.canvas.fit"),
                () -> Component.translatable("qolskills.canvas.fit." + fit), d -> { fit = Math.floorMod(fit + d, Canvas.FITS); w = canvas.w(); h = canvas.h(); send(); }));
        y += 16;
        addRenderableWidget(new Ui.Cycle(x, y, iw, 14, Component.translatable("qolskills.canvas.filter"),
                () -> Component.translatable("qolskills.canvas.filter." + filter), d -> {
                    int i = 0;
                    for (int k = 0; k < ORDER.length; k++) if (ORDER[k] == filter) i = k;
                    filter = ORDER[Math.floorMod(i + d, ORDER.length)];
                    w = canvas.w(); h = canvas.h();
                    send();
                }));
        y += 20;
        addRenderableWidget(new Ui.Toggle(x, y, iw, 14, Component.translatable("qolskills.canvas.frame"), () -> framed, v -> {
            framed = v; w = canvas.w(); h = canvas.h(); send(); rebuildWidgets();
        }));
        y += 18;
        if (framed) {
            pick = new ColorPick(x + (iw - ColorPick.W) / 2, y, frame, c -> { frame = c; w = canvas.w(); h = canvas.h(); send(); });
            addRenderableWidget(pick);
            y += ColorPick.H + 6;
        } else pick = null;
        addRenderableWidget(new Ui.Toggle(x, y, iw, 14, Component.translatable("qolskills.canvas.lock"), () -> lock, v -> {
            lock = v; w = canvas.w(); h = canvas.h(); send();
        }));
        y += 22;
        addRenderableWidget(new Ui.Btn(x, y, iw, 16, Component.translatable("qolskills.canvas.paste"), this::paste).good());
        y += 30;
        addRenderableWidget(new Ui.Btn(x, y, iw, 16, Component.translatable("gui.done"), this::onClose));
    }

    private void paste() {
        if (busy) return;
        busy = true;
        status = Component.translatable("qolskills.canvas.reading");
        String text = Clipboard.text();
        Util.ioPool().execute(() -> {
            byte[] raw = Clipboard.image(text);
            Minecraft.getInstance().execute(() -> {
                busy = false;
                if (raw == null) { status = Component.translatable("qolskills.canvas.none"); return; }
                try {
                    CanvasClient.upload(canvas.getId(), raw);
                    status = Component.translatable("qolskills.canvas.sent");
                } catch (Exception e) {
                    status = Component.translatable("qolskills.canvas.bad");
                }
            });
        });
    }

    /** Soltar un archivo de imagen o GIF encima del menú. */
    @Override
    public void onFilesDrop(java.util.List<java.nio.file.Path> files) {
        java.io.File f = files.stream().map(p -> Clipboard.file(p.toString())).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        if (f == null || busy) return;
        busy = true;
        status = Component.translatable("qolskills.canvas.reading");
        Util.ioPool().execute(() -> {
            byte[] raw;
            try { raw = java.nio.file.Files.readAllBytes(f.toPath()); } catch (Exception e) { raw = null; }
            byte[] r = raw;
            Minecraft.getInstance().execute(() -> {
                busy = false;
                try {
                    if (r == null) throw new IllegalStateException();
                    CanvasClient.upload(canvas.getId(), r);
                    status = Component.translatable("qolskills.canvas.sent");
                } catch (Exception e) {
                    status = Component.translatable("qolskills.canvas.bad");
                }
            });
        });
    }

    /** Nada de fondo ni desenfoque: se ve el cuadro detrás. */
    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    @Override
    protected void renderBlurredBackground(float pt) {}

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        for (Ui.Btn b : wButtons) b.active = fit != 1;
        for (Ui.Btn b : hButtons) b.active = fit != 2;
        int x = px(), y = py();
        Ui.card(g, x, y, PW, panelH, title);
        super.render(g, mx, my, pt);
        int cx = x + PW / 2;
        g.drawCenteredString(font, Component.translatable("qolskills.canvas.width", canvas.w()), cx, y + 25, fit != 1 ? Ui.TEXT : Ui.DIM);
        g.drawCenteredString(font, Component.translatable("qolskills.canvas.height", canvas.h()), cx, y + 43, fit != 2 ? Ui.TEXT : Ui.DIM);
        g.drawCenteredString(font, font.plainSubstrByWidth(status.getString(), PW - 8), cx, y + panelH - 46, Ui.DIM);
    }

    @Override public boolean isPauseScreen() { return false; }
}
