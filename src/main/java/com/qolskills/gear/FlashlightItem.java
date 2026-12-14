package com.qolskills.gear;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Linterna: clic derecho la enciende / apaga. Lleva una batería dentro (arrastra la batería encima en el inventario;
 * clic derecho con la mano vacía sobre la linterna la saca). Encendida gasta la batería poco a poco.
 * Va en la mano o en el slot de cinturón de Curios (alumbra hacia delante).
 */
public class FlashlightItem extends Item {
    public FlashlightItem(Properties p) { super(p); }

    private static boolean hasBattery(ItemStack st) { return Boolean.TRUE.equals(st.get(Gear.HAS_BATTERY.get())); }

    public static void toggle(Player p, ItemStack st) {
        Level lv = p.level();
        if (!hasBattery(st) || Gear.energy(st) <= 0) {
            if (!lv.isClientSide) p.displayClientMessage(Component.translatable(hasBattery(st) ? "qolskills.flashlight.empty" : "qolskills.flashlight.no_battery")
                    .withStyle(ChatFormatting.RED), true);
            st.set(Gear.ON.get(), false);
            return;
        }
        boolean on = !Boolean.TRUE.equals(st.get(Gear.ON.get()));
        st.set(Gear.ON.get(), on);
        lv.playSound(null, p.blockPosition(), on ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.PLAYERS, 0.5f, on ? 1.6f : 1.3f);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level lv, Player p, InteractionHand hand) {
        ItemStack st = p.getItemInHand(hand);
        if (!lv.isClientSide) toggle(p, st);
        return InteractionResultHolder.sidedSuccess(st, lv.isClientSide);
    }

    /** Batería en el cursor sobre la linterna = meterla; clic derecho con el cursor vacío = sacarla. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack me, ItemStack other, Slot slot, ClickAction act, Player p, SlotAccess carried) {
        if (other.is(Gear.BATTERY.get()) && !hasBattery(me)) {
            me.set(Gear.HAS_BATTERY.get(), true);
            me.set(Gear.ENERGY.get(), Gear.energy(other));
            other.shrink(1);
            p.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.5f, 1.8f);
            return true;
        }
        if (other.isEmpty() && act == ClickAction.SECONDARY && hasBattery(me)) {
            ItemStack bat = new ItemStack(Gear.BATTERY.get());
            bat.set(Gear.ENERGY.get(), Gear.energy(me));
            me.remove(Gear.HAS_BATTERY.get());
            me.remove(Gear.ENERGY.get());
            me.set(Gear.ON.get(), false);
            carried.set(bat);
            p.playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 0.5f, 1.8f);
            return true;
        }
        return false;
    }

    @Override public boolean isBarVisible(ItemStack st) { return hasBattery(st); }
    @Override public int getBarWidth(ItemStack st) { return BatteryItem.width(st); }
    @Override public int getBarColor(ItemStack st) { return BatteryItem.color(st); }
    @Override public boolean isFoil(ItemStack st) { return false; }

    @Override
    public void appendHoverText(ItemStack st, TooltipContext ctx, List<Component> tip, TooltipFlag f) {
        if (hasBattery(st)) BatteryItem.bar(st, tip);
        else tip.add(Component.translatable("qolskills.flashlight.no_battery").withStyle(ChatFormatting.RED));
        tip.add(Component.translatable(Gear.lit(st) ? "qolskills.flashlight.on" : "qolskills.flashlight.off").withStyle(ChatFormatting.YELLOW));
        tip.add(Component.translatable("qolskills.flashlight.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slotChanged) {
        return slotChanged || !a.is(b.getItem());   // que no "salte" en la mano al gastar batería
    }
}
