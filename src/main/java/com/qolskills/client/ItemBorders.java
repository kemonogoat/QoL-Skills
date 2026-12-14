package com.qolskills.client;

import com.qolskills.gear.Tiers;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Bordes de color en los slots (como Item Borders): por calidad (Tiers) o por rareza. */
public final class ItemBorders {
    private ItemBorders() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {   // arcos: el daño de flecha no es un atributo, se explica aquí
            var t = Tiers.tier(e.getItemStack());
            if (t != null && t.arrowMul() != 1) {
                int pct = (int) Math.round((t.arrowMul() - 1) * 100);
                e.getToolTip().add(Component.translatable("qolskills.tier.bow_damage", (pct > 0 ? "+" : "") + pct)
                        .withStyle(pct > 0 ? ChatFormatting.BLUE : ChatFormatting.RED));
            }
        });
    }

    public static int color(ItemStack st) {
        if (st.isEmpty()) return -1;
        int c = Tiers.color(st);
        if (c != -1) return c;
        Rarity r = st.getRarity();
        return switch (r) {
            case UNCOMMON -> 0xFFFF55;
            case RARE -> 0x55FFFF;
            case EPIC -> 0xFF55FF;
            default -> -1;
        };
    }

    /** Borde alrededor del ítem de 16x16 en (x, y): abajo intenso, arriba se desvanece. */
    public static void draw(GuiGraphics g, int x, int y, ItemStack st) {
        int c = color(st);
        if (c == -1) return;
        int strong = 0xFF000000 | c, faint = 0x30000000 | c;
        g.pose().pushPose();
        g.pose().translate(0, 0, 100);
        g.fill(x, y + 15, x + 16, y + 16, strong);
        g.fill(x, y, x + 16, y + 1, faint);
        g.fillGradient(x, y + 1, x + 1, y + 15, faint, strong);
        g.fillGradient(x + 15, y + 1, x + 16, y + 15, faint, strong);
        g.pose().popPose();
    }
}
