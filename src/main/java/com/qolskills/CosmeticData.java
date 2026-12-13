package com.qolskills;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;

/**
 * Datos por jugador. Índices 0..3 = cabeza, pecho, piernas, pies.
 * flags: bit i (0..3) = pieza secundaria oculta; bit 4+i = pieza original oculta;
 *        bit 8+i = efectos de la pieza secundaria desactivados por el jugador.
 */
public class CosmeticData implements INBTSerializable<CompoundTag> {
    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public final NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
    public int flags;
    public static final int VIS = 0, ORIG = 4, FX = 8, BITS = 12;

    // Estado en tiempo de ejecución (no se guarda)
    final ItemStack[] lastSent = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    int lastFlags = Integer.MIN_VALUE;
    boolean lastFx;
    final List<Map.Entry<Holder<Attribute>, ResourceLocation>> applied = new ArrayList<>();

    public static CosmeticData get(Player p) {
        return p.getData(QolSkills.DATA);
    }

    public boolean hidden(int bit) {
        return (flags >> bit & 1) != 0;
    }

    public void toggle(int bit) {
        flags ^= 1 << bit;
    }

    /** HEAD=0, CHEST=1, LEGS=2, FEET=3 */
    public static int index(EquipmentSlot s) {
        return 3 - s.getIndex();
    }

    /** Lo que se DIBUJA en el slot: cosmética visible > original visible > nada. */
    public static ItemStack visible(LivingEntity e, EquipmentSlot slot, ItemStack original) {
        if (!(e instanceof Player p) || slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) return original;
        CosmeticData d = get(p);
        int i = index(slot);
        ItemStack c = d.items.get(i);
        if (!c.isEmpty() && !d.hidden(i)) return c;
        return d.hidden(4 + i) ? ItemStack.EMPTY : original;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        ContainerHelper.saveAllItems(t, items, provider);
        t.putInt("flags", flags);
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag t) {
        ContainerHelper.loadAllItems(t, items, provider);
        flags = t.getInt("flags");
    }
}
