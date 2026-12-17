package com.qolskills.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Engranaje del inventario. Tres columnas con cajitas modernas:
 * - Opciones (estilo Barras/Vanilla, números, FPS de la HUD, JEI, editor de recetas) y presets de colores.
 * - Guía interactiva: tu inventario de verdad y una HUD de muestra. Clic en una zona = eliges ese elemento.
 * - Selector de color (HSV + opacidad + hex) del elemento elegido, aplicado al momento.
 */
public class ConfigScreen extends Screen {
    private final Screen back;
    private HudConfig.Element sel = HudConfig.Element.HEALTH;
    private float h, s, v, a;
    private int drag = -1;   // 0 = cuadro SV, 1 = tono, 2 = opacidad
    private EditBox hex, presetName;
    private static final int SV = 72, BAR = 8, LW = 124, CW = 216, RW = 112, GAP = 8;
    private static final int[] FPS = {15, 30, 60, 120, 0};

    private record Zone(int x, int y, int w, int h, HudConfig.Element el) {}

    private final List<Zone> zones = new ArrayList<>();

    public ConfigScreen(Screen back) {
        super(Component.translatable("qolskills.config.title"));
        this.back = back;
        load();
    }

    // ------------------------------------------------------------ geometría

    private int ox() { return Math.max(4, (width - (LW + CW + RW + GAP * 2)) / 2); }

    private int lx() { return ox(); }

    private int cx() { return ox() + LW + GAP; }

    private int rx() { return cx() + CW + GAP; }

    private int top() { return 22; }

    // ------------------------------------------------------------ color

    private void load() {
        int c = HudConfig.color(sel);
        float[] hsv = rgbToHsv((c >> 16) & 255, (c >> 8) & 255, c & 255);
        h = hsv[0]; s = hsv[1]; v = hsv[2];
        a = ((c >>> 24) & 255) / 255f;
        if (hex != null) hex.setValue(String.format("%08X", c));
    }

    private int current() {
        int rgb = Mth.hsvToRgb(h, s, v) & 0xFFFFFF;
        return (Math.round(a * 255) << 24) | rgb;
    }

    private void apply() {
        HudConfig.setColor(sel, current());
        if (hex != null && !hex.isFocused()) hex.setValue(String.format("%08X", current()));
    }

    private void select(HudConfig.Element el) {
        sel = el;
        load();
    }

    // ------------------------------------------------------------ widgets

    @Override
    protected void init() {
        int x = lx() + 4, y = top() + 20, w = LW - 8;
        addRenderableWidget(new Ui.Cycle(x, y, w, 14, Component.translatable("qolskills.config.style"),
                () -> Component.translatable(HudConfig.style() == HudConfig.Style.MODERN ? "qolskills.hud.modern" : "qolskills.hud.icons"),
                d -> HudConfig.toggleStyle()));
        y += 16;
        addRenderableWidget(new Ui.Toggle(x, y, w, 14, Component.translatable("qolskills.config.numbers"), HudConfig::numbers, b -> {
            HudConfig.setNumbers(b);
            HudConfig.save();
        }));
        y += 16;
        addRenderableWidget(new Ui.Cycle(x, y, w, 14, Component.translatable("qolskills.config.fps"),
                () -> HudConfig.fps() <= 0 ? Component.translatable("qolskills.config.fps.off") : Component.literal(String.valueOf(HudConfig.fps())),
                d -> {
                    int i = 0;
                    for (int k = 0; k < FPS.length; k++) if (FPS[k] == HudConfig.fps()) i = k;
                    HudConfig.setFps(FPS[Math.floorMod(i + d, FPS.length)]);
                    HudConfig.save();
                }));
        y += 16;
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) {
            addRenderableWidget(new Ui.Toggle(x, y, w, 14, Component.translatable("qolskills.config.jei"), HudConfig::jeiAlways, b -> {
                HudConfig.setJeiAlways(b);
                HudConfig.save();
                JeiBridge.apply();
            }));
            y += 16;
        }
        addRenderableWidget(new Ui.Btn(x, y, w, 14, Component.translatable("qolskills.recipes.title"), () ->
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.qolskills.Net.RecipeEditor(0, "", false))));
        optionsBottom = y + 20;
        // presets
        int py = optionsBottom + 4 + 20;
        presetName = Ui.field(x, py, w - 30, 14, Component.empty());
        presetName.setMaxLength(24);
        addRenderableWidget(presetName);
        addRenderableWidget(new Ui.Btn(x + w - 28, py, 28, 14, Component.translatable("qolskills.config.preset_save"), () -> {
            String n = presetName.getValue().strip();
            if (n.isEmpty()) n = Component.translatable("qolskills.config.preset").getString() + " " + (Presets.names().size() + 1);
            Presets.store(n);
            presetName.setValue("");
        }).good());
        // selector
        int rx = rx() + 4, ry = top() + 20 + SV + 30;
        hex = Ui.field(rx + 8, ry, 60, 14, Component.literal("AARRGGBB"));
        hex.setMaxLength(8);
        hex.setValue(String.format("%08X", current()));
        hex.setResponder(t -> {
            if (!hex.isFocused() || t.length() != 8) return;
            try {
                int c = (int) Long.parseLong(t, 16);
                float[] hsv = rgbToHsv((c >> 16) & 255, (c >> 8) & 255, c & 255);
                h = hsv[0]; s = hsv[1]; v = hsv[2]; a = ((c >>> 24) & 255) / 255f;
                HudConfig.setColor(sel, c);
            } catch (NumberFormatException ignored) {}
        });
        addRenderableWidget(hex);
        var reset = new ResetBtn(rx + 72, ry, 18, 14, () -> {
            HudConfig.setColor(sel, sel.def);
            load();
        });
        reset.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("qolskills.config.reset")));
        addRenderableWidget(reset);
        addRenderableWidget(new Ui.Btn(rx(), height - 24, RW, 16, Component.translatable("gui.done"), this::onClose));
    }

    private int optionsBottom;

    // ------------------------------------------------------------ dibujo

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, Ui.BG);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g, mx, my, pt);
        g.drawCenteredString(font, title, width / 2, 8, Ui.TEXT);
        // tarjetas de fondo (debajo de los widgets)
        Ui.card(g, lx(), top(), LW, optionsBottom - top(), Component.translatable("qolskills.config.options"));
        int presetsTop = optionsBottom + 4;
        Ui.card(g, lx(), presetsTop, LW, height - 8 - presetsTop, Component.translatable("qolskills.config.presets"));
        Ui.card(g, cx(), top(), CW, height - 8 - top(), Component.translatable("qolskills.config.guide"));
        Ui.card(g, rx(), top(), RW, SV + 70, Component.translatable(sel.key()));
        for (var r : renderables) r.render(g, mx, my, pt);
        presets(g, mx, my, presetsTop + 40);
        guide(g, mx, my);
        picker(g);
    }

    private void presets(GuiGraphics g, int mx, int my, int y) {
        int x = lx() + 4, w = LW - 8;
        List<String> names = Presets.names();
        if (names.isEmpty()) {
            g.drawString(font, Component.translatable("qolskills.config.preset_none"), x + 2, y + 2, Ui.DIM, false);
            return;
        }
        for (String n : names) {
            if (y + 12 > height - 10) break;
            boolean hov = Ui.in(mx, my, x, y, w - 14, 12);
            g.fill(x, y, x + w, y + 12, hov ? 0x60283060 : 0x30000000);
            g.drawString(font, font.plainSubstrByWidth(n, w - 18), x + 3, y + 2, hov ? Ui.TEXT : 0xFFC8C8D0, false);
            boolean xh = Ui.in(mx, my, x + w - 12, y, 12, 12);
            g.fill(x + w - 12, y, x + w, y + 12, xh ? 0xF0C83C3C : 0xA0962828);
            g.drawCenteredString(font, "×", x + w - 6, y + 2, 0xFFFFFFFF);
            y += 13;
        }
    }

    // ------------------------------------------------------------ guía

    /** Guía: panel de armadura secundaria + inventario vanilla tal cual + barra rápida + barras de la HUD. */
    private static final int GW = 26 + 6 + 176, GH = 166 + 10 + 24 + 12 + 50;
    private static final net.minecraft.resources.ResourceLocation INV = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png");
    private float gk = 1;
    private int gx, gy;

    private void layoutGuide() {
        int avail = height - 12 - (top() + 20);
        gk = Math.min(1f, avail / (float) GH);
        gx = cx() + Math.round((CW - GW * gk) / 2);
        gy = top() + 20;
    }

    private double lmx(double mx) { return (mx - gx) / gk; }

    private double lmy(double my) { return (my - gy) / gk; }

    private void guide(GuiGraphics g, int mx, int my) {
        zones.clear();
        layoutGuide();
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        var inv = p == null ? null : p.getInventory();
        int lx = (int) lmx(mx), ly = (int) lmy(my);
        g.pose().pushPose();
        g.pose().translate(gx, gy, 0);
        g.pose().scale(gk, gk, 1);
        // armadura secundaria (como en el inventario de verdad)
        boolean t = SlotTints.panelTint(g, HudConfig.Element.SECONDARY_PANEL);
        ModernGui.begin(HudConfig.Element.SECONDARY_PANEL);
        ClientUI.panel(g, 0, 0, 26, 80);
        for (int i = 0; i < 4; i++) g.blit(INV, 4, 4 + i * 18, 7, 7, 18, 18);
        ModernGui.end();
        if (t) g.setColor(1f, 1f, 1f, 1f);
        zones.add(new Zone(0, 0, 26, 80, HudConfig.Element.SECONDARY_PANEL));
        var cos = p == null ? null : com.qolskills.CosmeticData.get(p);
        for (int i = 0; i < 4; i++) slot(g, 5, 5 + i * 18, HudConfig.Element.SLOT_SECONDARY, cos == null ? ItemStack.EMPTY : cos.items.get(i));
        // Curios: panel con su propio color
        t = SlotTints.panelTint(g, HudConfig.Element.CURIOS_PANEL);
        ModernGui.begin(HudConfig.Element.CURIOS_PANEL);
        ClientUI.panel(g, 0, 86, 26, 62);
        for (int i = 0; i < 3; i++) g.blit(INV, 4, 90 + i * 18, 7, 7, 18, 18);
        ModernGui.end();
        if (t) g.setColor(1f, 1f, 1f, 1f);
        zones.add(new Zone(0, 86, 26, 62, HudConfig.Element.CURIOS_PANEL));
        for (int i = 0; i < 3; i++) slot(g, 5, 91 + i * 18, HudConfig.Element.SLOT_CURIOS, ItemStack.EMPTY);
        // inventario vanilla
        int ix = 32;
        t = SlotTints.panelTint(g, HudConfig.Element.GUI_PANEL);
        ModernGui.begin(HudConfig.Element.GUI_PANEL);
        g.blit(INV, ix, 0, 0, 0, 176, 166);
        ModernGui.end();
        if (t) g.setColor(1f, 1f, 1f, 1f);
        ModernGui.labels(true);
        g.drawString(font, Component.translatable("container.crafting"), ix + 97, 8, ModernGui.VANILLA_LABEL, false);
        ModernGui.labels(false);
        zones.add(new Zone(ix, 0, 176, 166, HudConfig.Element.GUI_PANEL));
        if (p != null) net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(g, ix + 26, 8, ix + 75, 78, 30, 0.0625f, lx, ly, p);
        for (int i = 0; i < 4; i++) slot(g, ix + 8, 8 + i * 18, HudConfig.Element.SLOT_ARMOR, inv == null ? ItemStack.EMPTY : inv.armor.get(3 - i));
        slot(g, ix + 77, 62, HudConfig.Element.SLOT_OFFHAND, inv == null ? ItemStack.EMPTY : inv.offhand.get(0));
        for (int r = 0; r < 2; r++)
            for (int c = 0; c < 2; c++) slot(g, ix + 98 + c * 18, 18 + r * 18, HudConfig.Element.SLOT_CONTAINER, ItemStack.EMPTY);
        slot(g, ix + 154, 28, HudConfig.Element.SLOT_CONTAINER, ItemStack.EMPTY);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) slot(g, ix + 8 + c * 18, 84 + r * 18, HudConfig.Element.SLOT_INVENTORY, inv == null ? ItemStack.EMPTY : inv.items.get(9 + r * 9 + c));
        for (int c = 0; c < 9; c++) slot(g, ix + 8 + c * 18, 142, HudConfig.Element.SLOT_HOTBAR, inv == null ? ItemStack.EMPTY : inv.items.get(c));
        // barra rápida de la HUD (modo barras): marco, casillas y la elegida
        int hx = (GW - 182) / 2, hy = 166 + 10;   // centrada en la guía
        g.fill(hx, hy, hx + 182, hy + 22, HudConfig.color(HudConfig.Element.HOTBAR_FRAME));
        zones.add(new Zone(hx, hy, 182, 22, HudConfig.Element.HOTBAR_FRAME));
        int selSlot = inv == null ? 0 : inv.selected;
        for (int i = 0; i < 9; i++) {
            int sx = hx + i * 20 + 1;
            Bars.slotBox(g, sx, hy + 1, i == selSlot);
            if (inv != null && !inv.items.get(i).isEmpty()) g.renderItem(inv.items.get(i), sx + 2, hy + 3);
            zones.add(new Zone(sx + 2, hy + 3, 16, 16, i == selSlot ? HudConfig.Element.HOTBAR_SELECTED : HudConfig.Element.HOTBAR_SLOT));
        }
        hud(g, hx, hy + 24 + 12);
        // zona bajo el ratón y la elegida
        Zone hov = null;
        for (Zone z : zones) if (Ui.in(lx, ly, z.x, z.y, z.w, z.h)) hov = z;
        for (Zone z : zones) if (z.el == sel) g.renderOutline(z.x - 1, z.y - 1, z.w + 2, z.h + 2, Ui.YELLOW);
        if (hov != null) g.renderOutline(hov.x - 1, hov.y - 1, hov.w + 2, hov.h + 2, 0xFFFFFFFF);
        g.pose().popPose();
        if (hov != null) g.renderTooltip(font, Component.translatable(hov.el.key()), mx, my);
    }

    /** Casilla de 16x16 en (x, y): tinte, objeto y zona clicable (con su marco de 1 px). */
    private void slot(GuiGraphics g, int x, int y, HudConfig.Element el, ItemStack st) {
        int c = HudConfig.color(el);
        if ((c >>> 24) > 0) g.fill(x, y, x + 16, y + 16, c);
        if (!st.isEmpty()) {
            g.renderItem(st, x, y);
            g.renderItemDecorations(font, st, x, y);
        }
        zones.add(new Zone(x - 1, y - 1, 18, 18, el));
    }

    /** HUD de muestra (modo barras), con cada parte bien separada para poder elegirla. */
    private void hud(GuiGraphics g, int x, int y) {
        int bw = 74, rx = x + 182;
        // armadura | aire
        icon(g, x, y, HudConfig.Element.ARMOR);
        bar(g, x + 12, y + 1, bw, 0.6f, HudConfig.color(HudConfig.Element.ARMOR));
        zones.add(new Zone(x, y - 2, 88, 10, HudConfig.Element.ARMOR));
        icon(g, rx - 7, y, HudConfig.Element.AIR);
        bar(g, rx - 12 - bw, y + 1, bw, 0.8f, HudConfig.color(HudConfig.Element.AIR));
        zones.add(new Zone(rx - 88, y - 2, 88, 10, HudConfig.Element.AIR));
        // absorción | saturación (franjas de arriba)
        int yb = y + 13;
        bar(g, x + 12, yb, bw / 2, 1f, HudConfig.color(HudConfig.Element.ABSORPTION));
        zones.add(new Zone(x, yb - 2, 88, 7, HudConfig.Element.ABSORPTION));
        bar(g, rx - 12 - bw / 2, yb, bw / 2, 1f, HudConfig.color(HudConfig.Element.SATURATION));
        zones.add(new Zone(rx - 88, yb - 2, 88, 7, HudConfig.Element.SATURATION));
        // vida | comida
        int yc = y + 23;
        icon(g, x, yc - 1, HudConfig.Element.HEALTH);
        bar(g, x + 12, yc, bw, 0.7f, HudConfig.color(HudConfig.Element.HEALTH));
        zones.add(new Zone(x, yc - 2, 88, 9, HudConfig.Element.HEALTH));
        icon(g, rx - 7, yc - 1, HudConfig.Element.FOOD);
        bar(g, rx - 12 - bw, yc, bw, 0.9f, HudConfig.color(HudConfig.Element.FOOD));
        zones.add(new Zone(rx - 88, yc - 2, 88, 9, HudConfig.Element.FOOD));
        // stamina
        int ys = y + 34;
        g.fill(x - 1, ys, x + 183, ys + 3, 0xA0000000);
        g.fill(x - 1, ys, x + 130, ys + 3, HudConfig.color(HudConfig.Element.STAMINA));
        zones.add(new Zone(x - 1, ys - 2, 184, 7, HudConfig.Element.STAMINA));
        // experiencia
        int yx = y + 44;
        g.fill(x - 1, yx - 1, x + 183, yx + 3, 0xC0000000);
        g.fill(x, yx, x + 182, yx + 2, 0xFF1A1A20);
        g.fill(x, yx, x + 70, yx + 2, HudConfig.color(HudConfig.Element.XP));
        zones.add(new Zone(x - 1, yx - 2, 184, 8, HudConfig.Element.XP));
    }

    private static void icon(GuiGraphics g, int x, int y, HudConfig.Element el) {
        g.fill(x, y, x + 7, y + 7, 0xC0000000);
        g.fill(x + 1, y + 1, x + 6, y + 6, HudConfig.color(el));
    }

    private static void bar(GuiGraphics g, int x, int y, int w, float f, int col) {
        g.fill(x - 1, y - 1, x + w + 1, y + 4, 0xC0000000);
        g.fill(x, y, x + w, y + 3, 0xFF1A1A20);
        g.fill(x, y, x + Math.round(w * f), y + 3, col);
    }

    // ------------------------------------------------------------ selector

    private int px() { return rx() + 4; }

    private int py() { return top() + 20; }

    private void picker(GuiGraphics g) {
        int px = px(), py = py();
        for (int i = 0; i < SV; i++) {
            int t = 0xFF000000 | Mth.hsvToRgb(h, i / (float) (SV - 1), 1f);
            g.fillGradient(px + i, py, px + i + 1, py + SV, t, 0xFF000000);
        }
        int cx = px + Math.round(s * (SV - 1)), cy = py + Math.round((1 - v) * (SV - 1));
        g.renderOutline(cx - 2, cy - 2, 5, 5, 0xFFFFFFFF);
        int hx = px + SV + 8;
        for (int i = 0; i < SV; i++) g.fill(hx, py + i, hx + BAR, py + i + 1, 0xFF000000 | Mth.hsvToRgb(i / (float) SV, 1f, 1f));
        int hy = py + Math.round(h * (SV - 1));
        g.renderOutline(hx - 1, hy - 1, BAR + 2, 3, 0xFFFFFFFF);
        int ax = hx + BAR + 8;
        checker(g, ax, py, BAR, SV, 4);
        int rgb = current() & 0xFFFFFF;
        g.fillGradient(ax, py, ax + BAR, py + SV, 0xFF000000 | rgb, rgb);
        int ay = py + Math.round((1 - a) * (SV - 1));
        g.renderOutline(ax - 1, ay - 1, BAR + 2, 3, 0xFFFFFFFF);
        // muestra
        int sy = py + SV + 6;
        checker(g, px, sy, RW - 8, 10, 5);
        g.fill(px, sy, px + RW - 8, sy + 10, current());
        g.drawString(font, "#", px, py + SV + 33, Ui.DIM, false);
    }

    private static void checker(GuiGraphics g, int x, int y, int w, int h, int c) {
        for (int yy = 0; yy < h; yy += c)
            for (int xx = 0; xx < w; xx += c)
                g.fill(x + xx, y + yy, x + Math.min(w, xx + c), y + Math.min(h, yy + c), ((xx + yy) / c) % 2 == 0 ? 0xFF808080 : 0xFFC0C0C0);
    }

    private boolean pick(double mx, double my, boolean start) {
        int px = px(), py = py(), hx = px + SV + 8, ax = hx + BAR + 8;
        if (start) {
            drag = -1;
            if (Ui.in(mx, my, px, py, SV, SV)) drag = 0;
            else if (Ui.in(mx, my, hx, py, BAR, SV)) drag = 1;
            else if (Ui.in(mx, my, ax, py, BAR, SV)) drag = 2;
        }
        if (drag < 0) return false;
        float fx = Mth.clamp((float) (mx - px) / (SV - 1), 0, 1), fy = Mth.clamp((float) (my - py) / (SV - 1), 0, 1);
        switch (drag) {
            case 0 -> { s = fx; v = 1 - fy; if (a <= 0) a = 1; }   // al elegir un color, opaco (si estaba transparente)
            case 1 -> { h = Math.min(0.999f, fy); if (a <= 0) a = 1; }
            default -> a = 1 - fy;
        }
        apply();
        return true;
    }

    // ------------------------------------------------------------ ratón

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (super.mouseClicked(mx, my, b)) return true;
        if (b != 0) return false;
        if (pick(mx, my, true)) return true;
        Zone hit = null;
        for (Zone z : zones) if (Ui.in(lmx(mx), lmy(my), z.x, z.y, z.w, z.h)) hit = z;   // la de encima
        if (hit != null) { select(hit.el); return true; }
        // presets
        int x = lx() + 4, w = LW - 8, y = optionsBottom + 4 + 40;
        for (String n : Presets.names()) {
            if (y + 12 > height - 10) break;
            if (Ui.in(mx, my, x + w - 12, y, 12, 12)) { Presets.delete(n); return true; }
            if (Ui.in(mx, my, x, y, w - 14, 12)) { Presets.apply(n); load(); return true; }
            y += 13;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (b == 0 && drag >= 0) return pick(mx, my, false);
        return super.mouseDragged(mx, my, b, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        drag = -1;
        return super.mouseReleased(mx, my, b);
    }

    @Override
    public void onClose() {
        HudConfig.save();
        Minecraft.getInstance().setScreen(back);
    }

    @Override public boolean isPauseScreen() { return false; }

    /** Flecha de restablecer dibujada a mano, grande y centrada en su cuadrito. */
    private static final class ResetBtn extends Ui.Btn {
        ResetBtn(int x, int y, int w, int h, Runnable r) {
            super(x, y, w, h, Component.empty(), r);
            setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("qolskills.config.reset")));
        }

        /** Arco de 3/4 de círculo con punta de flecha (10x10). */
        private static final String[] ICON = {
                "...####...",
                "..#....#..",
                ".#......#.",
                "#........#",
                "#........#",
                "#......###",
                "#.......#.",
                ".#........",
                "..#....#..",
                "...####..."};

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean hov = active && isHoveredOrFocused();
            g.fill(getX(), getY(), getX() + width, getY() + height, hov ? 0xC0303848 : 0xA0202028);
            g.fill(getX(), getY() + height - 1, getX() + width, getY() + height, Ui.LINE);
            int x0 = getX() + (width - 10) / 2, y0 = getY() + (height - 10) / 2;
            for (int r = 0; r < 10; r++)
                for (int c = 0; c < 10; c++)
                    if (ICON[r].charAt(c) == '#') g.fill(x0 + c, y0 + r, x0 + c + 1, y0 + r + 1, hov ? 0xFFFFFFFF : 0xFFD0D0D8);
        }
    }

    private static float[] rgbToHsv(int r, int g, int b) {
        float rf = r / 255f, gf = g / 255f, bf = b / 255f;
        float max = Math.max(rf, Math.max(gf, bf)), min = Math.min(rf, Math.min(gf, bf)), d = max - min;
        float hh = 0;
        if (d > 0) {
            if (max == rf) hh = ((gf - bf) / d) % 6;
            else if (max == gf) hh = (bf - rf) / d + 2;
            else hh = (rf - gf) / d + 4;
            hh /= 6;
            if (hh < 0) hh += 1;
        }
        return new float[]{hh, max == 0 ? 0 : d / max, max};
    }
}
