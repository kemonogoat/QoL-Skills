package com.qolskills.client;

import com.qolskills.Net;
import com.qolskills.recipes.RecipeEditorMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Editor de recetas (operadores). Izquierda: rejilla 3x3 + resultado, "con forma / sin forma" y Guardar.
 * Derecha: buscador de recetas por nombre del resultado o id, con [x] para quitarlas; abajo las quitadas/creadas
 * con [↺] para deshacer. Los cambios se aplican al instante a todo el servidor.
 */
public class RecipeEditorScreen extends AbstractContainerScreen<RecipeEditorMenu> {
    private static List<String> removed = new ArrayList<>(), added = new ArrayList<>();
    private boolean shapeless;
    private EditBox search;
    private final List<RecipeHolder<?>> results = new ArrayList<>();
    private String lastQuery = null;
    private static final int ROW = 18, PANEL = 210;

    public RecipeEditorScreen(RecipeEditorMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = 176;
        imageHeight = 166;
    }

    public static void state(Net.RecipeEditorState s) {
        removed = new ArrayList<>(s.removed());
        added = new ArrayList<>(s.added());
    }

    @Override
    protected void init() {
        super.init();
        leftPos = (width - imageWidth - PANEL - 6) / 2;
        int px = leftPos + imageWidth + 6;
        addRenderableWidget(new Ui.Btn(leftPos + 8, topPos - 22, 80, 16, this::mode, () -> shapeless = !shapeless));
        addRenderableWidget(new Ui.Btn(leftPos + 92, topPos - 22, 76, 16, Component.translatable("qolskills.recipes.save"),
                () -> PacketDistributor.sendToServer(new Net.RecipeEditor(1, "", shapeless))).good());
        search = Ui.field(px, topPos - 22, PANEL, 16, Component.translatable("qolskills.recipes.search"));
        addRenderableWidget(search);
    }

    private Component mode() { return Component.translatable(shapeless ? "qolskills.recipes.shapeless" : "qolskills.recipes.shaped"); }

    private void refresh() {
        String q = search.getValue().toLowerCase(Locale.ROOT).trim();
        if (q.equals(lastQuery)) return;
        lastQuery = q;
        results.clear();
        if (q.length() < 2) return;
        var mc = Minecraft.getInstance();
        var reg = mc.level.registryAccess();
        for (RecipeHolder<?> h : mc.level.getRecipeManager().getRecipes()) {
            ItemStack out = h.value().getResultItem(reg);
            if (h.id().toString().contains(q) || out.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q)) results.add(h);
            if (results.size() >= 60) break;
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int l = leftPos, t = topPos;
        g.fill(l, t, l + imageWidth, t + imageHeight, 0xFFC6C6C6);
        g.renderOutline(l, t, imageWidth, imageHeight, 0xFF555555);
        for (Slot s : menu.slots) {
            g.fill(l + s.x - 1, t + s.y - 1, l + s.x + 17, t + s.y + 17, 0xFF373737);
            g.fill(l + s.x, t + s.y, l + s.x + 16, t + s.y + 16, 0xFF8B8B8B);
        }
        g.drawString(font, "→", l + 94, t + 39, 0xFF404040, false);
        int px = l + imageWidth + 6;
        g.fill(px, t, px + PANEL, t + imageHeight, 0xC0101010);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 6, 0x404040, false);
        g.drawString(font, playerInventoryTitle, 8, 73, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        refresh();
        int px = leftPos + imageWidth + 6, y = topPos + 3;
        var reg = Minecraft.getInstance().level.registryAccess();
        ItemStack tip = ItemStack.EMPTY;
        int shown = 0;
        for (RecipeHolder<?> h : results) {
            if (shown >= 5) break;
            String id = h.id().toString();
            ItemStack out = h.value().getResultItem(reg);
            g.renderItem(out, px + 2, y);
            g.drawString(font, font.plainSubstrByWidth(id, PANEL - 40), px + 21, y + 4, 0xE0E0E0, false);
            button(g, px + PANEL - 14, y + 3, "x", 0xFFB03030, mx, my);
            if (mx >= px + 2 && mx < px + 18 && my >= y && my < y + 16) tip = out;
            y += ROW;
            shown++;
        }
        if (results.isEmpty() && search.getValue().length() >= 2) { g.drawString(font, Component.translatable("qolskills.recipes.nothing"), px + 4, y + 4, 0x909090, false); y += ROW; }
        y = Math.max(y, topPos + 5 * ROW + 6);
        g.drawString(font, Component.translatable("qolskills.recipes.changes"), px + 4, y, 0xFFD060, false);
        y += 11;
        for (String id : changes()) {
            if (y > topPos + imageHeight - 12) break;
            boolean rem = removed.contains(id);
            g.drawString(font, (rem ? "− " : "+ ") + font.plainSubstrByWidth(id, PANEL - 34), px + 4, y + 1, rem ? 0xFF8080 : 0x80FF80, false);
            button(g, px + PANEL - 14, y, "↺", 0xFF3070B0, mx, my);
            y += 12;
        }
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mx, my);
        renderTooltip(g, mx, my);
    }

    private List<String> changes() {
        List<String> l = new ArrayList<>(removed);
        l.addAll(added);
        return l;
    }

    private void button(GuiGraphics g, int x, int y, String s, int col, int mx, int my) {
        boolean hov = mx >= x && mx < x + 11 && my >= y && my < y + 11;
        g.fill(x, y, x + 11, y + 11, hov ? col | 0xFF000000 : (col & 0x00FFFFFF) | 0xA0000000);
        g.drawCenteredString(font, s, x + 6, y + 2, 0xFFFFFF);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int px = leftPos + imageWidth + 6, y = topPos + 3, bx = px + PANEL - 14;
        int shown = 0;
        for (RecipeHolder<?> h : results) {
            if (shown >= 5) break;
            if (mx >= bx && mx < bx + 11 && my >= y + 3 && my < y + 14) {
                PacketDistributor.sendToServer(new Net.RecipeEditor(2, h.id().toString(), false));
                lastQuery = null;
                return true;
            }
            y += ROW;
            shown++;
        }
        if (results.isEmpty() && search.getValue().length() >= 2) y += ROW;
        y = Math.max(y, topPos + 5 * ROW + 6) + 11;
        for (String id : changes()) {
            if (y > topPos + imageHeight - 12) break;
            if (mx >= bx && mx < bx + 11 && my >= y && my < y + 11) {
                PacketDistributor.sendToServer(new Net.RecipeEditor(3, id, false));
                lastQuery = null;
                return true;
            }
            y += 12;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (search.isFocused() && key != 256) return search.keyPressed(key, scan, mods) || true;
        return super.keyPressed(key, scan, mods);
    }
}
