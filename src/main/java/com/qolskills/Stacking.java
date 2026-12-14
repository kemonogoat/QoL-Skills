package com.qolskills;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.KnowledgeBookItem;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.item.WritableBookItem;
import net.minecraft.world.item.WrittenBookItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

/**
 * Pasivo: lo que normalmente no se apila (o se apila a 16) se apila hasta 64 si es idéntico: pociones, perlas, camas,
 * pasteles, botes, sillas de montar, discos... Se dejan como están los que perderían el montón entero al usarse o no
 * pueden apilarse por diseño: ítems con durabilidad, cubos, sopas/estofados, libros encantados y de escribir, saquitos,
 * y los ítems de otros mods (solo se tocan los de vanilla).
 */
public final class Stacking {
    private Stacking() {}

    static void register(IEventBus modBus) { modBus.addListener(Stacking::modify); }

    private static boolean eligible(Item it) {
        var c = it.components();
        int max = c.getOrDefault(DataComponents.MAX_STACK_SIZE, 64);
        if (max >= 64 || c.has(DataComponents.MAX_DAMAGE)) return false;
        if (it instanceof BucketItem || it instanceof MilkBucketItem || it instanceof SolidBucketItem || it instanceof BundleItem
                || it instanceof EnchantedBookItem || it instanceof WritableBookItem || it instanceof WrittenBookItem || it instanceof KnowledgeBookItem)
            return false;
        var food = c.get(DataComponents.FOOD);
        if (food != null && food.usingConvertsTo().isPresent()) return false;   // sopas: se cambiarían todas por un cuenco
        if (c.has(DataComponents.BUNDLE_CONTENTS)) return false;
        // solo vanilla: muchos ítems de otros mods (armas, mochilas...) asumen que van de uno en uno
        return BuiltInRegistries.ITEM.getKey(it).getNamespace().equals("minecraft");
    }

    private static void modify(ModifyDefaultComponentsEvent e) {
        e.modifyMatching(Stacking::eligible, b -> b.set(DataComponents.MAX_STACK_SIZE, 64));
    }
}
