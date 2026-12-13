package com.qolskills;

import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class CosmeticSlot extends Slot {
    /** Columna visible (solo cliente). */
    public static boolean shown = false;

    private static final ResourceLocation[] ICONS = {
            InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};

    private final Player player;
    public final int idx;

    public CosmeticSlot(Player player, int idx) {
        super(new CosmeticContainer(player), idx, -2000, -2000);
        this.player = player;
        this.idx = idx;
    }

    @Override public boolean mayPlace(ItemStack s) { return s.canEquip(CosmeticData.SLOTS[idx], player); }
    @Override public int getMaxStackSize() { return 1; }
    @Override public boolean isActive() { return !player.level().isClientSide || shown; }
    @Override public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() { return Pair.of(InventoryMenu.BLOCK_ATLAS, ICONS[idx]); }

    @Override
    public void setChanged() {
        super.setChanged();
        // En creativo el cliente manda los cambios (vanilla solo sincroniza slots 1..45)
        if (player.level().isClientSide && player.isCreative())
            PacketDistributor.sendToServer(new Net.CreativeSet(idx, getItem().copy()));
    }
}
