package com.qolskills;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Pasivo: al hacer clic en una oferta del aldeano se hace el trueque directamente (una vez por clic) si tienes lo
 * necesario en el inventario o en una mochila que lleves (cualquier ítem con inventario: Sophisticated Backpacks,
 * Traveler's Backpack si lo expone, en el inventario o en Curios). El resto del aldeano queda igual.
 */
public final class QuickTrade {
    private QuickTrade() {}

    public static void trade(ServerPlayer p, int idx) {
        if (!(p.containerMenu instanceof MerchantMenu m)) return;
        var offers = m.getOffers();
        if (idx < 0 || idx >= offers.size()) return;
        MerchantOffer o = offers.get(idx);
        if (o.isOutOfStock()) return;
        m.setSelectionHint(idx);
        m.tryMoveItems(idx);   // vanilla: pasa lo que haya en el inventario a los huecos de pago
        fill(p, m.getSlot(0), o.getItemCostA(), o.getCostA().getCount());
        o.getItemCostB().ifPresent(c -> fill(p, m.getSlot(1), c, o.getCostB().getCount()));
        Slot res = m.getSlot(2);
        if (!res.hasItem()) return;
        ItemStack got = res.safeTake(res.getItem().getCount(), res.getItem().getCount(), p);
        if (!got.isEmpty() && !p.getInventory().add(got)) p.drop(got, false);
        m.broadcastChanges();
    }

    /** Completa un hueco de pago sacando de las mochilas lo que falte. */
    private static void fill(ServerPlayer p, Slot slot, ItemCost cost, int need) {
        ItemStack cur = slot.getItem();
        if (!cur.isEmpty() && !cost.test(cur)) return;
        int missing = need - cur.getCount();
        if (missing <= 0) return;
        for (IItemHandler h : handlers(p)) {
            for (int i = 0; i < h.getSlots() && missing > 0; i++) {
                ItemStack in = h.getStackInSlot(i);
                if (in.isEmpty() || !cost.test(in)) continue;
                if (!cur.isEmpty() && !ItemStack.isSameItemSameComponents(cur, in)) continue;
                ItemStack out = h.extractItem(i, Math.min(missing, in.getMaxStackSize() - cur.getCount()), false);
                if (out.isEmpty()) continue;
                if (cur.isEmpty()) cur = out;
                else cur.grow(out.getCount());
                missing -= out.getCount();
            }
        }
        slot.set(cur);
    }

    /** Inventarios de ítems que lleva el jugador (mochilas en el inventario, armadura o Curios). */
    private static List<IItemHandler> handlers(ServerPlayer p) {
        List<IItemHandler> out = new ArrayList<>();
        List<ItemStack> stacks = new ArrayList<>(p.getInventory().items);
        stacks.addAll(p.getInventory().armor);
        stacks.addAll(p.getInventory().offhand);
        stacks.addAll(com.qolskills.gear.Curios.all(p));
        for (ItemStack st : stacks) {
            if (st.isEmpty()) continue;
            IItemHandler h = st.getCapability(Capabilities.ItemHandler.ITEM);
            if (h != null) out.add(h);
        }
        return out;
    }
}
