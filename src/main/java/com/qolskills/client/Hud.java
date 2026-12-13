package com.qolskills.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * HUD junto a la barra rápida:
 * - Izquierda: las 4 piezas de armadura en una cuadrícula 2x2 con iconos pequeños y su desgaste.
 * - Derecha: flecha del dash (como la del Geometry Dash) que se rellena de abajo arriba mientras se recarga.
 */
public final class Hud {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private Hud() {}

    static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.options.hideGui || p.isSpectator()) return;
        int cx = g.guiWidth() / 2, bottom = g.guiHeight();
        boolean offLeft = !p.getOffhandItem().isEmpty() && p.getMainArm() == HumanoidArm.RIGHT;
        boolean offRight = !p.getOffhandItem().isEmpty() && p.getMainArm() == HumanoidArm.LEFT;

        // ---- armadura
        boolean any = false;
        for (EquipmentSlot s : ARMOR) any |= !p.getItemBySlot(s).isEmpty();
        if (any) {
            int cell = 11, x0 = cx - 91 - (offLeft ? 29 : 0) - 4 - cell * 2 - 1, y0 = bottom - 23;
            g.fill(x0 - 2, y0 - 2, x0 + cell * 2 + 3, y0 + cell * 2 + 3, 0x60000000);
            for (int i = 0; i < 4; i++) {
                ItemStack st = p.getItemBySlot(ARMOR[i]);
                int x = x0 + (i % 2) * (cell + 1), y = y0 + (i / 2) * (cell + 1);
                g.fill(x, y, x + cell, y + cell, 0x50000000);
                if (st.isEmpty()) continue;
                g.pose().pushPose();
                g.pose().translate(x + 1, y + 0.5f, 0);
                g.pose().scale(0.56f, 0.56f, 1);
                g.renderItem(st, 0, 0);
                g.pose().popPose();
                if (st.isDamageableItem()) {   // desgaste: barrita abajo, verde -> rojo
                    float f = 1f - st.getDamageValue() / (float) st.getMaxDamage();
                    int w = Math.max(1, Math.round((cell - 2) * f));
                    int col = 0xFF000000 | net.minecraft.util.Mth.hsvToRgb(f / 3f, 1f, 1f);
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 200);
                    g.fill(x + 1, y + cell - 2, x + cell - 1, y + cell - 1, 0xFF000000);
                    g.fill(x + 1, y + cell - 2, x + 1 + w, y + cell - 1, col);
                    if (f < 0.15f && (p.tickCount / 8) % 2 == 0) g.fill(x, y, x + cell, y + cell, 0x60FF2020);   // casi rota: parpadea
                    g.pose().popPose();
                }
            }
        }

        // ---- dash
        if (Stamina.dashUnlocked() && !p.isCreative()) {
            int x0 = cx + 91 + (offRight ? 29 : 0) + 6, h = 11, y0 = bottom - 11 - (22 - h) / 2;
            float prog = Stamina.dashProgress();
            boolean ready = prog >= 1f;
            int fillFrom = y0 + h - Math.round(h * prog);
            int body = ready ? ((p.tickCount / 10) % 2 == 0 ? 0xFF5CE8FF : 0xFF9CF4FF) : 0xFFE8C840, empty = 0xFF2A2A34, edge = 0xFF0A2028;
            // flecha compacta tipo ➤ (como la del árbol): muesca atrás y punta a la derecha
            for (int r = 0; r < h; r++) {
                float t = Math.abs(r - (h - 1) / 2f) / ((h - 1) / 2f);   // 0 en el centro, 1 en los bordes
                int back = x0 + Math.round((1 - t) * 3), tip = x0 + 1 + Math.round((1 - t) * 9);
                int y = y0 + r;
                g.fill(back - 1, y, tip + 2, y + 1, edge);
                if (r == 0 || r == h - 1) continue;
                g.fill(back, y, tip + 1, y + 1, y >= fillFrom ? body : empty);
                if (y >= fillFrom) g.fill(back, y, back + 1, y + 1, 0xFFE8FCFF);   // brillo en el borde de atrás
            }
        }
    }
}
