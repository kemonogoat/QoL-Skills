package com.qolskills;

import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Vista de Container sobre el attachment (se busca cada vez: el attachment puede reemplazarse al cargar). */
public record CosmeticContainer(Player player) implements Container {
    private NonNullList<ItemStack> items() { return CosmeticData.get(player).items; }

    @Override public int getContainerSize() { return 4; }
    @Override public boolean isEmpty() { return items().stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int i) { return items().get(i); }
    @Override public ItemStack removeItem(int i, int n) { return ContainerHelper.removeItem(items(), i, n); }
    @Override public ItemStack removeItemNoUpdate(int i) { return ContainerHelper.takeItem(items(), i); }
    @Override public void setItem(int i, ItemStack s) { items().set(i, s); }
    @Override public int getMaxStackSize() { return 1; }
    @Override public void setChanged() {}
    @Override public boolean stillValid(Player p) { return true; }
    @Override public void clearContent() { items().clear(); }
}
