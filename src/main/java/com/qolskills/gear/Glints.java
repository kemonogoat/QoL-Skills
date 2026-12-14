package com.qolskills.gear;

import com.mojang.serialization.Codec;
import com.qolskills.QolSkills;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * - Mesa de encantamientos: sección para cambiar el color del brillo de un objeto ya encantado (gratis).
 * - Yunque: el nombre puede llevar color; renombrar sin nada en la segunda casilla no gasta el yunque.
 */
public final class Glints {
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, QolSkills.MODID);
    public static final Supplier<DataComponentType<Integer>> COLOR = COMPONENTS.registerComponentType("glint_color",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));
    /** Color del cristal corazón (tinte). */
    public static final Supplier<DataComponentType<Integer>> HEART = COMPONENTS.registerComponentType("heart_color",
            b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.INT));
    /** Color elegido para el nombre en el yunque (por jugador; se olvida al salir). */
    private static final Map<UUID, Integer> NAME_COLOR = new HashMap<>();

    private Glints() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener((AnvilRepairEvent e) -> { if (e.getRight().isEmpty()) e.setBreakChance(0f); });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> NAME_COLOR.remove(e.getEntity().getUUID()));
    }

    public static int color(ItemStack st) {
        if (st.isEmpty()) return -1;
        Integer c = st.get(COLOR.get());
        return c == null ? -1 : c & 0xFFFFFF;
    }

    public static boolean enchanted(ItemStack st) {
        var s = st.get(DataComponents.STORED_ENCHANTMENTS);
        return st.isEnchanted() || (s != null && !s.isEmpty()) || st.hasFoil();
    }

    /** Paquete: color del brillo (-1 = quitar) del objeto en la mesa de encantamientos. */
    public static void setGlint(ServerPlayer p, int rgb) {
        if (!(p.containerMenu instanceof EnchantmentMenu m)) return;
        ItemStack st = m.getSlot(0).getItem();
        if (st.isEmpty() || !enchanted(st)) return;
        if (rgb < 0) st.remove(COLOR.get());
        else st.set(COLOR.get(), rgb & 0xFFFFFF);
        m.getSlot(0).setChanged();
        m.broadcastChanges();
    }

    /** Paquete: color del nombre en el yunque (-1 = sin color). */
    public static void setNameColor(ServerPlayer p, int rgb) {
        if (rgb < 0) NAME_COLOR.remove(p.getUUID());
        else NAME_COLOR.put(p.getUUID(), rgb & 0xFFFFFF);
        if (p.containerMenu instanceof AnvilMenu m) m.createResult();
    }

    public static Integer nameColor(net.minecraft.world.entity.player.Player p) { return NAME_COLOR.get(p.getUUID()); }

    public static Component colored(String name, int rgb) { return Component.literal(name).withColor(rgb); }
}
