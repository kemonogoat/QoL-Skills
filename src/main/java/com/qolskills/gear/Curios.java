package com.qolskills.gear;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Acceso a Curios por reflexión (sin depender del mod). */
public final class Curios {
    private static Method inv, find, stack, findAll;
    private static boolean tried, ok;

    private Curios() {}

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        try {
            if (!ModList.get().isLoaded("curios")) return false;
            inv = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosInventory", LivingEntity.class);
            find = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler").getMethod("findFirstCurio", Predicate.class);
            stack = Class.forName("top.theillusivec4.curios.api.SlotResult").getMethod("stack");
            findAll = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler").getMethod("findCurios", Predicate.class);
            ok = true;
        } catch (Throwable t) {
            ok = false;
        }
        return ok;
    }

    /**
     * Slots de Curios del jugador: id del tipo de slot -> {normales, cosméticos} (pueden ser null). Vacío si no hay Curios.
     */
    public static java.util.Map<String, net.neoforged.neoforge.items.IItemHandlerModifiable[]> slots(LivingEntity e) {
        java.util.Map<String, net.neoforged.neoforge.items.IItemHandlerModifiable[]> out = new java.util.LinkedHashMap<>();
        if (!init()) return out;
        try {
            Optional<?> h = (Optional<?>) inv.invoke(null, e);
            if (h.isEmpty()) return out;
            Object map = h.get().getClass().getMethod("getCurios").invoke(h.get());
            for (var en : ((java.util.Map<?, ?>) map).entrySet()) {
                Object sh = en.getValue();
                Class<?> c = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
                var st = (net.neoforged.neoforge.items.IItemHandlerModifiable) c.getMethod("getStacks").invoke(sh);
                var co = (net.neoforged.neoforge.items.IItemHandlerModifiable) c.getMethod("getCosmeticStacks").invoke(sh);
                out.put((String) en.getKey(), new net.neoforged.neoforge.items.IItemHandlerModifiable[]{st, co});
            }
        } catch (Throwable t) {
            // nada
        }
        return out;
    }

    /** Todos los ítems equipados en Curios. */
    public static java.util.List<ItemStack> all(LivingEntity e) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        if (!init()) return out;
        try {
            Optional<?> h = (Optional<?>) inv.invoke(null, e);
            if (h.isEmpty()) return out;
            Predicate<ItemStack> any = s -> !s.isEmpty();
            for (Object r : (java.util.List<?>) findAll.invoke(h.get(), any)) out.add((ItemStack) stack.invoke(r));
        } catch (Throwable t) {
            // nada
        }
        return out;
    }

    /** Primer ítem de Curios que cumple la condición (el ItemStack real del slot), o EMPTY. */
    public static ItemStack find(LivingEntity e, Predicate<ItemStack> p) {
        if (!init()) return ItemStack.EMPTY;
        try {
            Optional<?> h = (Optional<?>) inv.invoke(null, e);
            if (h.isEmpty()) return ItemStack.EMPTY;
            Optional<?> r = (Optional<?>) find.invoke(h.get(), p);
            return r.isEmpty() ? ItemStack.EMPTY : (ItemStack) stack.invoke(r.get());
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }
}
