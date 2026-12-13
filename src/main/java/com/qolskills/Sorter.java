package com.qolskills;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Ordenar: junta montones iguales y los coloca por tipo (orden del registro), nombre y cantidad. */
public final class Sorter {
    private Sorter() {}

    public static void sort(ServerPlayer p, boolean container) {
        AbstractContainerMenu m = container ? p.containerMenu : p.inventoryMenu;
        if (m == null) return;
        List<Slot> slots = new ArrayList<>();
        for (Slot s : m.slots) {
            boolean inv = s.container == p.getInventory();
            if (container ? inv : !inv || s.getContainerSlot() < 9 || s.getContainerSlot() >= 36) continue;
            if (s.getClass() != Slot.class && !(s instanceof ShulkerBoxSlot)) continue;   // solo almacenamiento normal
            if (!s.mayPickup(p)) continue;
            slots.add(s);
        }
        if (slots.isEmpty()) return;
        List<ItemStack> merged = new ArrayList<>();
        for (Slot s : slots) {
            ItemStack st = s.getItem().copy();
            if (st.isEmpty()) continue;
            for (ItemStack o : merged) {
                if (st.isEmpty()) break;
                if (ItemStack.isSameItemSameComponents(o, st) && o.getCount() < o.getMaxStackSize()) {
                    int mv = Math.min(st.getCount(), o.getMaxStackSize() - o.getCount());
                    o.grow(mv);
                    st.shrink(mv);
                }
            }
            if (!st.isEmpty()) merged.add(st);
        }
        merged.sort(Comparator.<ItemStack>comparingInt(s -> BuiltInRegistries.ITEM.getId(s.getItem()))
                .thenComparing(s -> s.getHoverName().getString())
                .thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed()));
        if (merged.size() > slots.size()) return;   // no debería pasar
        for (int i = 0; i < slots.size(); i++) slots.get(i).set(i < merged.size() ? merged.get(i) : ItemStack.EMPTY);
        m.broadcastChanges();
    }
}
