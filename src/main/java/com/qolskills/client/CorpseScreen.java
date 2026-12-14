package com.qolskills.client;

import com.qolskills.Net;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Lo que lleva un cadáver y el botón "Transferir" (cada ítem vuelve a su slot). */
public class CorpseScreen extends Screen {
    final int entity;
    private List<ItemStack> items;
    private static final int COLS = 9, CELL = 18;

    CorpseScreen(int entity, String name, List<ItemStack> items) {
        super(Component.translatable("entity.qolskills.corpse.of", name));
        this.entity = entity;
        this.items = items;
    }

    void update(List<ItemStack> items) { this.items = items; }

    private int rows() { return Math.max(1, (items.size() + COLS - 1) / COLS); }

    private int left() { return (width - COLS * CELL) / 2; }

    private int top() { return Math.max(24, (height - rows() * CELL - 40) / 2); }

    @Override
    protected void init() {
        int y = top() + rows() * CELL + 8;
        addRenderableWidget(Button.builder(Component.translatable("qolskills.corpse.transfer"),
                b -> PacketDistributor.sendToServer(new Net.CorpseTransfer(entity))).bounds(width / 2 - 82, y, 80, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width / 2 + 2, y, 80, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        rebuildWidgets();   // por si cambia el número de filas tras transferir
        super.render(g, mx, my, pt);
        int l = left(), t = top();
        g.drawCenteredString(font, title, width / 2, t - 14, 0xFFFFFF);
        if (items.isEmpty()) g.drawCenteredString(font, Component.translatable("qolskills.corpse.empty"), width / 2, t + 4, 0xAAAAAA);
        ItemStack hover = ItemStack.EMPTY;
        for (int i = 0; i < items.size(); i++) {
            int x = l + (i % COLS) * CELL, y = t + (i / COLS) * CELL;
            g.fill(x, y, x + CELL - 1, y + CELL - 1, 0x80000000);
            ItemStack st = items.get(i);
            g.renderItem(st, x + 1, y + 1);
            g.renderItemDecorations(font, st, x + 1, y + 1);
            if (mx >= x && mx < x + CELL - 1 && my >= y && my < y + CELL - 1) hover = st;
        }
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
    }

    @Override public boolean isPauseScreen() { return false; }
}
