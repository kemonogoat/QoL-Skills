package com.qolskills.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** Tinte de color de los slots, por tipo (configurable con el engranaje del inventario). */
public final class SlotTints {
    private SlotTints() {}

    static HudConfig.Element kind(Slot s) {
        var p = Minecraft.getInstance().player;
        if (s.getClass().getName().contains("curios")) return HudConfig.Element.SLOT_CURIOS;
        if (s instanceof com.qolskills.CosmeticSlot) return HudConfig.Element.SLOT_SECONDARY;
        if (s.getClass().getSimpleName().equals("ArmorSlot")) return HudConfig.Element.SLOT_ARMOR;
        if (p != null && s.container == p.getInventory()) {
            int i = s.getContainerSlot();
            if (i < 9) return HudConfig.Element.SLOT_HOTBAR;
            if (i < 36) return HudConfig.Element.SLOT_INVENTORY;
            if (i < 40) return HudConfig.Element.SLOT_ARMOR;
            return HudConfig.Element.SLOT_OFFHAND;
        }
        return HudConfig.Element.SLOT_CONTAINER;
    }

    /** Tinte (que multiplica) del fondo de los inventarios; true si hay que quitarlo luego. */
    public static boolean panelTint(GuiGraphics g, HudConfig.Element el) {
        int c = HudConfig.color(el) | 0xFF000000;
        if (c == 0xFFFFFFFF || ModernGui.modern()) return false;   // en modern el color lo pone el shader
        g.setColor(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, 1f);
        return true;
    }

    public static void draw(GuiGraphics g, AbstractContainerScreen<?> screen, Slot s) {
        int c = HudConfig.color(kind(s));
        if ((c >>> 24) == 0) return;
        g.fill(s.x, s.y, s.x + 16, s.y + 16, c);
    }
}
