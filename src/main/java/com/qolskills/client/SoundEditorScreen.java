package com.qolskills.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;

/**
 * Editor de sonidos (solo en este cliente): los últimos 60 sonidos que sonaron antes de abrir Música y sonidos, los que
 * ya tocaste o los que encuentre el buscador. Cada fila: ▶ para oírlo, deslizador de volumen 0-100 % y ↺ para dejarlo
 * como estaba.
 */
public class SoundEditorScreen extends Screen {
    private enum Tab { RECENT, MODIFIED }

    private static final int PW = 330, ROW = 18, SL = 96;
    private final Screen back;
    private EditBox search;
    private Tab tab = Tab.RECENT;
    private List<ResourceLocation> rows = List.of();
    private String lastQuery = "";
    private double scroll;
    private ResourceLocation dragging;
    private SoundInstance preview;

    public SoundEditorScreen(Screen back) {
        super(Component.translatable("qolskills.sounds.title"));
        this.back = back;
    }

    private int px() { return (width - PW) / 2; }

    private int listTop() { return 64; }

    private int listBottom() { return height - 34; }

    @Override
    protected void init() {
        int x = px();
        search = Ui.field(x, 24, PW, 16, Component.translatable("qolskills.sounds.search"));
        search.setResponder(q -> refresh());
        addRenderableWidget(search);
        addRenderableWidget(new Ui.Btn(x, 44, PW / 2 - 1, 14,
                () -> Component.translatable("qolskills.sounds.recent", SoundTweaks.recent().size()).withColor(tab == Tab.RECENT ? 0xFFB8C0FF : Ui.TEXT),
                () -> { tab = Tab.RECENT; refresh(); }));
        addRenderableWidget(new Ui.Btn(x + PW / 2 + 1, 44, PW / 2 - 1, 14,
                () -> Component.translatable("qolskills.sounds.modified", SoundTweaks.modified().size()).withColor(tab == Tab.MODIFIED ? 0xFFB8C0FF : Ui.TEXT),
                () -> { tab = Tab.MODIFIED; refresh(); }));
        addRenderableWidget(new Ui.Btn(x + PW - 100, height - 26, 100, 18, Component.translatable("gui.done"), this::onClose));
        refresh();
    }

    private void refresh() {
        String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        if (!q.equals(lastQuery)) scroll = 0;
        lastQuery = q;
        List<ResourceLocation> out = new ArrayList<>();
        if (!q.isEmpty()) {   // buscador: todos los sonidos del juego y de los mods
            for (ResourceLocation id : Minecraft.getInstance().getSoundManager().getAvailableSounds())
                if (id.toString().contains(q) || pretty(id).toLowerCase(Locale.ROOT).contains(q)) out.add(id);
            out.sort(null);
            if (out.size() > 400) out = out.subList(0, 400);
        } else out.addAll(tab == Tab.RECENT ? SoundTweaks.recent() : SoundTweaks.modified());
        rows = out;
    }

    /** "entity.creeper.primed" → "entity / creeper / primed" (y el mod si no es Minecraft). */
    private static String pretty(ResourceLocation id) {
        String p = id.getPath().replace('.', ' ').replace('_', ' ');
        return id.getNamespace().equals("minecraft") ? p : id.getNamespace() + ": " + p;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g, mx, my, pt);
        g.fill(0, 0, width, height, 0x60000000);
        g.drawCenteredString(font, title, width / 2, 8, Ui.TEXT);
        int x = px(), top = listTop(), bot = listBottom();
        Ui.card(g, x - 4, top - 2, PW + 8, bot - top + 4, null);
        g.enableScissor(x - 4, top, x + PW + 4, bot);
        int y = top - (int) scroll;
        for (ResourceLocation id : rows) {
            if (y + ROW >= top && y < bot) row(g, id, x, y, mx, my);
            y += ROW;
        }
        g.disableScissor();
        if (rows.isEmpty()) {
            Component msg = Component.translatable(!lastQuery.isEmpty() ? "qolskills.sounds.nothing" : tab == Tab.RECENT ? "qolskills.sounds.no_recent" : "qolskills.sounds.no_modified");
            g.drawCenteredString(font, msg, width / 2, top + 10, Ui.DIM);
        }
        int max = maxScroll();
        if (max > 0) {   // barrita de scroll
            int h = bot - top, bh = Math.max(16, h * h / (h + max)), by = top + (int) ((h - bh) * scroll / max);
            g.fill(x + PW + 1, by, x + PW + 3, by + bh, 0x80FFFFFF);
        }
        g.drawString(font, Component.translatable("qolskills.sounds.hint"), x, height - 21, Ui.DIM, false);
        super.render(g, mx, my, pt);
    }

    private void row(GuiGraphics g, ResourceLocation id, int x, int y, int mx, int my) {
        boolean hov = Ui.in(mx, my, x, y, PW, ROW - 1) && my >= listTop() && my < listBottom();
        g.fill(x, y, x + PW, y + ROW - 1, hov ? 0x40303848 : 0x30000000);
        // ▶
        boolean ph = hov && Ui.in(mx, my, x + 1, y + 1, 15, ROW - 3);
        g.fill(x + 1, y + 1, x + 16, y + ROW - 2, ph ? 0xC0287A38 : 0x80202028);
        int tx = x + 6, ty = y + 4;   // triángulo de 7 px
        for (int i = 0; i < 5; i++) g.fill(tx + i, ty + i, tx + i + 1, ty + 9 - i, ph ? 0xFFFFFFFF : 0xFFB8F0C0);
        // nombre
        float f = SoundTweaks.factor(id);
        int sx = x + PW - SL - 40;
        String name = font.plainSubstrByWidth(pretty(id), sx - (x + 22) - 4);
        g.drawString(font, name, x + 21, y + 5, f < 1f ? 0xFFFFD27A : Ui.TEXT, false);
        // deslizador
        int sy = y + 4, sh = ROW - 9;
        g.fill(sx, sy, sx + SL, sy + sh, 0xA0101014);
        int fx = sx + Math.round((SL - 2) * f) + 1;
        g.fill(sx + 1, sy + sh - 3, fx, sy + sh - 1, f <= 0 ? 0xC0E04848 : 0xC07C8CFF);
        g.fill(fx - 2, sy, fx + 2, sy + sh, Ui.in(mx, my, sx, sy, SL, sh) || id.equals(dragging) ? 0xFFFFFFFF : 0xFFC8CCE0);
        String pct = f <= 0 ? Component.translatable("qolskills.sounds.muted").getString() : Math.round(f * 100) + "%";
        g.drawString(font, pct, sx + SL + 5, y + 5, f <= 0 ? 0xFFFF7070 : Ui.DIM, false);
        // ↺
        int rx = x + PW - 15;
        boolean rh = hov && Ui.in(mx, my, rx, y + 1, 14, ROW - 3);
        if (f < 1f) {
            g.fill(rx, y + 1, rx + 14, y + ROW - 2, rh ? 0xC0303848 : 0x80202028);
            g.drawCenteredString(font, "↺", rx + 7, y + 5, rh ? 0xFFFFFFFF : 0xFFC0C0C8);
        }
    }

    private int maxScroll() { return Math.max(0, rows.size() * ROW - (listBottom() - listTop())); }

    private ResourceLocation rowAt(double mx, double my) {
        if (my < listTop() || my >= listBottom() || mx < px() || mx >= px() + PW) return null;
        int i = (int) ((my - listTop() + scroll) / ROW);
        return i >= 0 && i < rows.size() ? rows.get(i) : null;
    }

    private int rowY(ResourceLocation id) { return listTop() - (int) scroll + rows.indexOf(id) * ROW; }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (super.mouseClicked(mx, my, b)) return true;
        ResourceLocation id = rowAt(mx, my);
        if (id == null || b != 0) return false;
        int x = px(), y = rowY(id), sx = x + PW - SL - 40;
        if (Ui.in(mx, my, x + 1, y + 1, 15, ROW - 3)) { play(id); return true; }
        if (Ui.in(mx, my, x + PW - 15, y + 1, 14, ROW - 3) && SoundTweaks.factor(id) < 1f) { SoundTweaks.set(id, 1f); return true; }
        if (Ui.in(mx, my, sx - 2, y + 2, SL + 4, ROW - 5)) { dragging = id; slide(mx); return true; }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (dragging != null) { slide(mx); return true; }
        return super.mouseDragged(mx, my, b, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        if (dragging != null) {
            ResourceLocation id = dragging;
            dragging = null;
            if (tab == Tab.MODIFIED && lastQuery.isEmpty()) refresh();
            play(id);   // al soltar, cómo suena ahora
            return true;
        }
        return super.mouseReleased(mx, my, b);
    }

    private void slide(double mx) {
        int sx = px() + PW - SL - 40;
        SoundTweaks.set(dragging, (float) Mth.clamp((mx - sx - 1) / (SL - 2), 0, 1));
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Mth.clamp(scroll - sy * ROW * 2, 0, maxScroll());
        return true;
    }

    private void play(ResourceLocation id) {
        var sm = Minecraft.getInstance().getSoundManager();
        if (preview != null) sm.stop(preview);
        preview = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(id), 1f, 1f);
        sm.play(preview);
    }

    @Override
    public void removed() {
        if (preview != null) Minecraft.getInstance().getSoundManager().stop(preview);
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(back); }
}
