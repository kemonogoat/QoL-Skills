package com.qolskills.client;

import com.mojang.datafixers.util.Either;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Como AppleSkin: al pasar el cursor por una comida, cuántos muslos recupera y cuánta saturación da. */
public final class FoodTip {
    public record Data(int food, float sat) implements TooltipComponent {}

    private static final ResourceLocation FULL = ResourceLocation.withDefaultNamespace("hud/food_full"),
            HALF = ResourceLocation.withDefaultNamespace("hud/food_half"), EMPTY = ResourceLocation.withDefaultNamespace("hud/food_empty");

    private FoodTip() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientTooltipComponentFactoriesEvent e) -> e.register(Data.class, Comp::new));
        NeoForge.EVENT_BUS.addListener((RenderTooltipEvent.GatherComponents e) -> {
            var p = Minecraft.getInstance().player;
            if (p == null || e.getItemStack().isEmpty()) return;
            var fp = e.getItemStack().getFoodProperties(p);
            if (fp == null || fp.nutrition() <= 0 && fp.saturation() <= 0) return;
            var list = e.getTooltipElements();
            list.add(Math.min(1, list.size()), Either.right(new Data(fp.nutrition(), fp.saturation())));
        });
    }

    private record Comp(Data d) implements ClientTooltipComponent {
        private int icons() { return Math.min(10, (d.food + 1) / 2); }

        private String text() {
            String sat = d.sat == Math.floor(d.sat) ? String.valueOf((int) d.sat) : String.format(java.util.Locale.ROOT, "%.1f", d.sat);
            return Component.translatable("qolskills.food.tip", d.food, sat).getString();
        }

        @Override public int getHeight() { return 11; }

        @Override public int getWidth(Font font) { return icons() * 8 + 3 + font.width(text()); }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics g) {
            int n = icons();
            for (int i = 0; i < n; i++) {
                int ix = x + i * 8;
                g.blitSprite(EMPTY, ix, y, 9, 9);
                g.blitSprite(i * 2 + 1 < d.food ? FULL : HALF, ix, y, 9, 9);
            }
            g.drawString(font, text(), x + n * 8 + 3, y + 1, 0xFFFFD86A, true);
        }
    }
}
