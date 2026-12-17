package com.qolskills.storage.client;

import com.qolskills.storage.StationMenu;
import com.qolskills.storage.Storage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Estación de señal: canal, interruptor y vista previa de qué inventarios (bloques o entidades) transmite. */
public class StationScreen extends AbstractContainerScreen<StationMenu> {
    private static final int W = 220, LX = 7, LY = 38, ROW = 20;
    private int rows = 5, scroll;

    public StationScreen(StationMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = W;
    }

    @Override
    protected void init() {
        rows = Math.max(3, Math.min(8, (height - LY - 30) / ROW));
        imageHeight = LY + rows * ROW + 20;
        super.init();
    }

    private boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    private int count() { return menu.info == null ? 0 : menu.info.sources().size(); }

    private int maxScroll() { return Math.max(0, count() - rows); }

    private boolean on() { return menu.info == null || menu.info.on(); }

    private int channel() { return menu.info == null ? 0 : menu.info.channel(); }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        g.setColor(1f, 1f, 1f, 1f);
        Theme t = Theme.current();
        int x = leftPos, y = topPos;
        t.panel(g, x, y, imageWidth, imageHeight);
        // estilo (arriba a la derecha)
        String style = Component.translatable(t.key()).getString();
        int sw = font.width(style) + 8, bx = x + W - 7 - sw;
        t.button(g, font, style, bx, y + 4, sw, 12, in(mx, my, bx, y + 4, sw, 12));
        // fila: canal  < #n >     [ interruptor ]
        int ry = y + 19;
        g.drawString(font, Component.translatable("qolskills.storage.channel"), x + 8, ry + 2, t.text, false);
        int cx = x + 60;
        t.button(g, font, "<", cx, ry, 10, 12, in(mx, my, cx, ry, 10, 12));
        String ch = "#" + channel();
        g.drawString(font, ch, cx + 23 - font.width(ch) / 2, ry + 2, t.text, false);
        t.button(g, font, ">", cx + 36, ry, 10, 12, in(mx, my, cx + 36, ry, 10, 12));
        // interruptor
        int sx = x + W - 7 - 26;
        boolean on = on();
        g.fill(sx, ry + 1, sx + 26, ry + 11, on ? 0xFF3FAE55 : (t.bevel ? t.dark : 0xFF3A3A42));
        g.fill(on ? sx + 15 : sx + 1, ry + 2, on ? sx + 25 : sx + 11, ry + 10, 0xFFF0F0F0);
        Component st = Component.translatable(on ? "qolskills.storage.on" : "qolskills.storage.off");
        g.drawString(font, st, sx - 4 - font.width(st), ry + 2, on ? t.text : t.dim, false);
        // lista de inventarios
        int lx = x + LX, ly = y + LY, lw = W - 14 - 6;
        t.well(g, lx, ly, lw + 6, rows * ROW);
        if (menu.info != null) {
            var src = menu.info.sources();
            for (int i = 0; i < rows; i++) {
                int k = scroll + i;
                if (k >= src.size()) break;
                var s = src.get(k);
                int yy = ly + i * ROW;
                if (in(mx, my, lx, yy, lw, ROW)) g.fill(lx + 1, yy, lx + lw, yy + ROW, t.hover);
                g.renderItem(s.icon(), lx + 3, yy + 2);
                String slots = s.used() + "/" + s.total();
                int swd = font.width(slots);
                g.drawString(font, font.plainSubstrByWidth(s.name().getString(), lw - 26 - swd - 6), lx + 23, yy + 2, t.text, false);
                String pos = s.pos().getX() + ", " + s.pos().getY() + ", " + s.pos().getZ() + "  ·  " + StorageClient.count(s.items());
                small(g, pos, lx + 23, yy + 12, t.dim);
                g.drawString(font, slots, lx + lw - 3 - swd, yy + 6, t.dim, false);
            }
            if (src.isEmpty()) {
                Component c = Component.translatable("qolskills.storage.nosources");
                g.drawString(font, c, lx + (lw - font.width(c)) / 2, ly + rows * ROW / 2 - 4, t.dim, false);
            }
        }
        int bx2 = lx + lw + 1;
        g.fill(bx2, ly + 1, bx2 + 4, ly + rows * ROW - 1, 0x30000000);
        if (maxScroll() > 0) {
            int sh = rows * ROW, th = Math.max(10, sh * rows / count()), ty = ly + 1 + (sh - 2 - th) * scroll / maxScroll();
            g.fill(bx2, ty, bx2 + 4, ty + th, t.accent);
        }
        Component range = Component.translatable("qolskills.storage.range", Storage.RANGE_CHUNKS, count());
        g.drawString(font, range, x + 8, ly + rows * ROW + 6, t.dim, false);
    }

    private void small(GuiGraphics g, String s, int x, int y, int col) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.drawString(font, s, 0, 0, col, false);
        g.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 6, Theme.current().text, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }

    private void send(int ch, boolean on) {
        PacketDistributor.sendToServer(new Storage.SetChannel(menu.containerId, Math.floorMod(ch, Storage.MAX_CHANNEL + 1), on));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = leftPos, y = topPos, ry = y + 19, cx = x + 60, sx = x + W - 7 - 26;
        String style = Component.translatable(Theme.current().key()).getString();
        int sw = font.width(style) + 8;
        if (in(mx, my, x + W - 7 - sw, y + 4, sw, 12)) { Theme.cycle(); return true; }
        int step = hasShiftDown() ? 10 : 1;
        if (in(mx, my, cx, ry, 10, 12)) { send(channel() - step, on()); return true; }
        if (in(mx, my, cx + 36, ry, 10, 12)) { send(channel() + step, on()); return true; }
        if (in(mx, my, sx - 40, ry, 66, 12)) { send(channel(), !on()); return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(sy)));
        return true;
    }
}
