package com.qolskills.client;

import com.qolskills.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Botoncitos de "ordenar" en el inventario (tu inventario) y en cofres / shulkers (el contenedor y tu inventario). */
public final class SortButtons {
    private record Placed(SortBtn b, boolean container) {}

    private static final List<Placed> PLACED = new ArrayList<>();

    private SortButtons() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SortButtons::init);
        NeoForge.EVENT_BUS.addListener(SortButtons::render);
    }

    private static int storageSlots(AbstractContainerScreen<?> s) {
        var p = Minecraft.getInstance().player;
        int n = 0;
        for (Slot sl : s.getMenu().slots)
            if (sl.container != p.getInventory() && (sl.getClass() == Slot.class || sl instanceof ShulkerBoxSlot)) n++;
        return n;
    }

    private static void init(ScreenEvent.Init.Post e) {
        PLACED.clear();
        if (!(e.getScreen() instanceof AbstractContainerScreen<?> s) || Minecraft.getInstance().player == null) return;
        if (s instanceof InventoryScreen) add(e, false);
        else if (s.getClass().getSimpleName().contains("Creative")) return;
        else if (storageSlots(s) >= 9) { add(e, true); add(e, false); }
        place(s);
    }

    private static void add(ScreenEvent.Init.Post e, boolean container) {
        SortBtn b = new SortBtn(container);
        PLACED.add(new Placed(b, container));
        e.addListener(b);
    }

    /** Posición según el panel (se recoloca si el libro de recetas lo mueve). */
    private static void place(AbstractContainerScreen<?> s) {
        int l = s.getGuiLeft(), t = s.getGuiTop(), w = s.getXSize(), h = s.getYSize();
        for (Placed p : PLACED) {
            if (s instanceof InventoryScreen) p.b.setPosition(l + 160, t + 71);
            else if (p.container) p.b.setPosition(l + w - 18, t + 5);
            else p.b.setPosition(l + w - 18, t + h - 95);
        }
    }

    private static void render(ScreenEvent.Render.Pre e) {
        if (!PLACED.isEmpty() && e.getScreen() instanceof AbstractContainerScreen<?> s) place(s);
    }

    private static final class SortBtn extends Button {
        SortBtn(boolean container) {
            super(0, 0, 11, 10, Component.translatable("qolskills.sort"), b -> PacketDistributor.sendToServer(new Net.Sort(container)), DEFAULT_NARRATION);
            setTooltip(Tooltip.create(Component.translatable(container ? "qolskills.sort.container" : "qolskills.sort.inventory")));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int x = getX(), y = getY();
            boolean h = isHoveredOrFocused();
            g.fill(x, y, x + width, y + height, h ? 0xFF6A6A78 : 0xFF4A4A54);
            g.fill(x, y, x + width, y + 1, 0xFF8A8A96);
            g.fill(x, y + height - 1, x + width, y + height, 0xFF2A2A30);
            int c = h ? 0xFFFFFFFF : 0xFFD0D0D8;   // icono: tres rayas de mayor a menor
            g.fill(x + 2, y + 2, x + 9, y + 3, c);
            g.fill(x + 2, y + 4, x + 7, y + 5, c);
            g.fill(x + 2, y + 6, x + 5, y + 7, c);
            g.fill(x + 8, y + 4, x + 9, y + 8, c);   // flechita abajo
            g.fill(x + 7, y + 6, x + 10, y + 7, c);
        }
    }
}
