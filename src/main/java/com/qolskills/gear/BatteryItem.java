package com.qolskills.gear;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Batería recargable (FE). Se mete en la linterna arrastrándola encima en el inventario. */
public class BatteryItem extends Item {
    public BatteryItem(Properties p) { super(p); }

    static void bar(ItemStack st, List<Component> tip) {
        int e = Gear.energy(st);
        tip.add(Component.translatable("qolskills.energy", String.format("%,d", e), String.format("%,d", Gear.CAPACITY),
                Math.round(100f * e / Gear.CAPACITY)).withStyle(ChatFormatting.GRAY));
    }

    static int width(ItemStack st) { return Math.round(13f * Gear.energy(st) / Gear.CAPACITY); }

    static int color(ItemStack st) { return Mth.hsvToRgb(Gear.energy(st) / (float) Gear.CAPACITY / 3f, 1f, 1f); }

    @Override public boolean isBarVisible(ItemStack st) { return true; }
    @Override public int getBarWidth(ItemStack st) { return width(st); }
    @Override public int getBarColor(ItemStack st) { return color(st); }

    @Override
    public void appendHoverText(ItemStack st, TooltipContext ctx, List<Component> tip, TooltipFlag f) {
        bar(st, tip);
        tip.add(Component.translatable("qolskills.battery.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
