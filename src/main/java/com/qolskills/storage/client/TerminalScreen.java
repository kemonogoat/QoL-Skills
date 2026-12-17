package com.qolskills.storage.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.qolskills.mixin.SlotAccessor;
import com.qolskills.storage.Storage;
import com.qolskills.storage.TerminalMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Terminal: lista vertical de todo lo que hay en la red (icono, nombre y cantidad), con buscador
 * (por nombre, o @mod) y tu inventario abajo.
 * Clic: un stack a la mano · clic derecho: medio · shift: al inventario · con algo en la mano: lo guarda (derecho: uno).
 */
public class TerminalScreen extends AbstractContainerScreen<TerminalMenu> {
    private static final int W = 194, LX = 7, LY = 34, LW = 174, ROW = 18;

    private EditBox search;
    private int rows = 6, scroll, invY;
    private long seenVersion = -1;
    private String seenQuery = "";
    private final List<Integer> shown = new ArrayList<>();
    private boolean dragBar;

    public TerminalScreen(TerminalMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = W;
    }

    private Theme th() { return Theme.current(); }

    @Override
    protected void init() {
        rows = Math.max(3, Math.min(9, (height - LY - 16 - 82 - 12) / ROW));
        invY = LY + rows * ROW + 16;
        imageHeight = invY + 82;
        super.init();
        for (int i = 0; i < 36; i++) {
            SlotAccessor a = (SlotAccessor) menu.slots.get(i);
            int c = i % 9;
            a.sa$setX(17 + c * 18);
            a.sa$setY(i < 27 ? invY + (i / 9) * 18 : invY + 58);
        }
        String q = search == null ? "" : search.getValue();
        search = new EditBox(font, leftPos + LX + 4, topPos + 21, LW - 8, 10, Component.translatable("qolskills.storage.search"));
        search.setBordered(false);
        search.setMaxLength(64);
        search.setValue(q);
        search.setHint(Component.translatable("qolskills.storage.search.hint"));
        addRenderableWidget(search);
        seenVersion = -1;
    }

    // ------------------------------------------------------------ filtro

    private void refilter() {
        String q = search.getValue().trim().toLowerCase(Locale.ROOT);
        if (menu.version == seenVersion && q.equals(seenQuery)) return;
        seenVersion = menu.version;
        seenQuery = q;
        shown.clear();
        String[] terms = q.isEmpty() ? new String[0] : q.split("\\s+");
        List<ItemStack> it = menu.items;
        for (int i = 0; i < it.size(); i++) if (matches(it.get(i), terms)) shown.add(i);
        shown.sort((a, b) -> {
            int c = Long.compare(menu.counts.get(b), menu.counts.get(a));
            return c != 0 ? c : it.get(a).getHoverName().getString().compareToIgnoreCase(it.get(b).getHoverName().getString());
        });
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    private static boolean matches(ItemStack st, String[] terms) {
        if (terms.length == 0) return true;
        String name = null;
        for (String t : terms) {
            if (t.startsWith("@")) {
                String mod = t.substring(1), ns = BuiltInRegistries.ITEM.getKey(st.getItem()).getNamespace();
                if (ns.startsWith(mod)) continue;
                var info = ModList.get().getModContainerById(ns);
                if (info.isPresent() && info.get().getModInfo().getDisplayName().toLowerCase(Locale.ROOT).replace(" ", "").startsWith(mod)) continue;
                return false;
            }
            if (name == null) name = st.getHoverName().getString().toLowerCase(Locale.ROOT);
            if (!name.contains(t)) return false;
        }
        return true;
    }

    private int maxScroll() { return Math.max(0, shown.size() - rows); }

    // ------------------------------------------------------------ pintar

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        g.setColor(1f, 1f, 1f, 1f);
        refilter();
        Theme t = th();
        int x = leftPos, y = topPos;
        t.panel(g, x, y, imageWidth, imageHeight);
        // cabecera: canal y estilo
        int bx = x + W - 7;
        String style = Component.translatable(t.key()).getString();
        int sw = font.width(style) + 8;
        bx -= sw;
        t.button(g, font, style, bx, y + 4, sw, 12, in(mx, my, bx, y + 4, sw, 12));
        String ch = "#" + menu.channel;
        int cw = 46;
        bx -= cw + 4;
        t.button(g, font, "<", bx, y + 4, 10, 12, in(mx, my, bx, y + 4, 10, 12));
        t.button(g, font, ">", bx + cw - 10, y + 4, 10, 12, in(mx, my, bx + cw - 10, y + 4, 10, 12));
        g.drawString(font, ch, bx + cw / 2 - font.width(ch) / 2, y + 6, t.text, false);
        // buscador
        t.well(g, x + LX, y + 18, LW + 6, 14);
        search.setTextColor(t.text);
        // lista
        int ly = y + LY, lx = x + LX;
        t.well(g, lx, ly, LW + 6, rows * ROW);
        int hov = rowAt(mx, my);
        for (int i = 0; i < rows; i++) {
            int k = scroll + i;
            if (k >= shown.size()) break;
            int idx = shown.get(k), ry = ly + i * ROW;
            if (hov == k) g.fill(lx + 1, ry, lx + LW, ry + ROW, t.hover);
            ItemStack st = menu.items.get(idx);
            g.renderItem(st, lx + 2, ry + 1);
            String cnt = StorageClient.count(menu.counts.get(idx));
            int cwid = font.width(cnt);
            String name = font.plainSubstrByWidth(st.getHoverName().getString(), LW - 26 - cwid - 6);
            g.drawString(font, name, lx + 22, ry + 5, t.text, false);
            g.drawString(font, cnt, lx + LW - 3 - cwid, ry + 5, t.dim, false);
        }
        if (shown.isEmpty()) {
            Component c = Component.translatable(menu.items.isEmpty() ? "qolskills.storage.empty" : "qolskills.storage.nomatch");
            g.drawString(font, c, lx + (LW - font.width(c)) / 2, ly + rows * ROW / 2 - 4, t.dim, false);
        }
        // barra de desplazamiento
        int sx = lx + LW + 1, sh = rows * ROW;
        g.fill(sx, ly + 1, sx + 4, ly + sh - 1, 0x30000000);
        if (maxScroll() > 0) {
            int th = Math.max(10, sh * rows / shown.size()), ty = ly + 1 + (sh - 2 - th) * scroll / maxScroll();
            g.fill(sx, ty, sx + 4, ty + th, t.accent);
        } else g.fill(sx, ly + 1, sx + 4, ly + sh - 1, t.bevel ? t.wellLight & 0x60FFFFFF : 0x20FFFFFF);
        // slots del inventario
        for (int i = 0; i < 36; i++) {
            var s = menu.slots.get(i);
            t.slot(g, x + s.x, y + s.y);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        Theme t = th();
        g.drawString(font, title, 8, 6, t.text, false);
        g.drawString(font, playerInventoryTitle, 8, invY - 11, t.text, false);
        String info = Component.translatable("qolskills.storage.info", menu.sources, menu.stations).getString();
        g.drawString(font, info, W - 8 - font.width(info), invY - 11, t.dim, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
        int k = rowAt(mx, my);
        if (k >= 0 && menu.getCarried().isEmpty()) {
            ItemStack st = menu.items.get(shown.get(k));
            List<Component> tip = new ArrayList<>(getTooltipFromContainerItem(st));
            tip.add(Component.translatable("qolskills.storage.count", String.format(Locale.ROOT, "%,d", menu.counts.get(shown.get(k))))
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
            g.renderTooltip(font, tip, st.getTooltipImage(), st, mx, my);
        }
    }

    private boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    /** Índice en shown de la fila bajo el ratón, o -1. */
    private int rowAt(double mx, double my) {
        int lx = leftPos + LX, ly = topPos + LY;
        if (!in(mx, my, lx, ly, LW, rows * ROW)) return -1;
        int k = scroll + (int) ((my - ly) / ROW);
        return k < shown.size() ? k : -1;
    }

    // ------------------------------------------------------------ ratón y teclado

    private void send(ItemStack proto, int mode) {
        PacketDistributor.sendToServer(new Storage.TermAction(menu.containerId, proto, mode));
    }

    private void channel(int d) {
        int c = Math.floorMod(menu.channel + d, Storage.MAX_CHANNEL + 1);
        menu.channel = c;
        PacketDistributor.sendToServer(new Storage.SetChannel(menu.containerId, c, true));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = leftPos, y = topPos;
        if (!in(mx, my, search.getX() - 4, search.getY() - 3, LW + 6, 14)) search.setFocused(false);
        // cabecera
        String style = Component.translatable(th().key()).getString();
        int sw = font.width(style) + 8, bx = x + W - 7 - sw;
        if (in(mx, my, bx, y + 4, sw, 12)) { Theme.cycle(); return true; }
        bx -= 46 + 4;
        int step = hasShiftDown() ? 10 : 1;
        if (in(mx, my, bx, y + 4, 10, 12)) { channel(-step); return true; }
        if (in(mx, my, bx + 36, y + 4, 10, 12)) { channel(step); return true; }
        // barra
        int sx = x + LX + LW + 1, ly = y + LY;
        if (in(mx, my, sx - 1, ly, 6, rows * ROW)) { dragBar = true; dragTo(my); return true; }
        // lista
        if (in(mx, my, x + LX, ly, LW, rows * ROW)) {
            if (!menu.getCarried().isEmpty()) send(ItemStack.EMPTY, button == 1 ? 4 : 3);
            else {
                int k = rowAt(mx, my);
                if (k >= 0) send(menu.items.get(shown.get(k)), hasShiftDown() ? 2 : button == 1 ? 1 : 0);
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private void dragTo(double my) {
        int ly = topPos + LY, sh = rows * ROW;
        scroll = (int) Math.round((my - ly) / sh * maxScroll());
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (dragBar) { dragTo(my); return true; }
        return super.mouseDragged(mx, my, b, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        dragBar = false;
        return super.mouseReleased(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (in(mx, my, leftPos, topPos, imageWidth, invY - 14)) {
            scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(sy) * (hasShiftDown() ? rows : 1)));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (search.isFocused()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { search.setFocused(false); return true; }
            search.keyPressed(key, scan, mods);
            return true;
        }
        // cualquier letra empieza a buscar (salvo la tecla del inventario, que cierra)
        if (minecraft != null && minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scan))) return super.keyPressed(key, scan, mods);
        if (key == GLFW.GLFW_KEY_F && hasControlDown() || key == GLFW.GLFW_KEY_SLASH) {
            search.setFocused(true);
            setFocused(search);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (search.isFocused()) return search.charTyped(c, mods);
        return super.charTyped(c, mods);
    }
}
