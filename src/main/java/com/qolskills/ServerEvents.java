package com.qolskills;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ServerEvents {
    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerEvents::tick);
        bus.addListener(ServerEvents::drops);
        bus.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof Player t && e.getEntity() instanceof ServerPlayer sp)
                PacketDistributor.sendToPlayer(sp, sync(t));
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> resend(e.getEntity()));
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> resend(e.getEntity()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> resend(e.getEntity()));
    }

    private static void resend(Player p) {
        CosmeticData.get(p).lastFlags = Integer.MIN_VALUE;
    }

    static Net.Sync sync(Player p) {
        CosmeticData d = CosmeticData.get(p);
        return new Net.Sync(p.getId(), d.items.stream().map(ItemStack::copy).toList(), d.flags, Config.COSMETIC_EFFECTS.get());
    }

    /** Detecta cambios (4 comparaciones por tick) -> sincroniza y recalcula atributos. */
    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        CosmeticData d = CosmeticData.get(sp);
        boolean fx = Config.COSMETIC_EFFECTS.get();
        boolean changed = d.flags != d.lastFlags || fx != d.lastFx;
        for (int i = 0; i < 4; i++) {
            if (!ItemStack.matches(d.items.get(i), d.lastSent[i])) {
                d.lastSent[i] = d.items.get(i).copy();
                changed = true;
            }
        }
        if (changed) {
            d.lastFlags = d.flags;
            d.lastFx = fx;
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, sync(sp));
            applyEffects(sp, d, fx);
        }
    }

    /** Si la config lo permite, la armadura cosmética suma sus atributos (ids propios, no chocan con la original). */
    private static void applyEffects(ServerPlayer sp, CosmeticData d, boolean fx) {
        for (var en : d.applied) {
            AttributeInstance inst = sp.getAttribute(en.getKey());
            if (inst != null) inst.removeModifier(en.getValue());
        }
        d.applied.clear();
        if (!fx) return;
        for (int i = 0; i < 4; i++) {
            ItemStack s = d.items.get(i);
            if (s.isEmpty() || d.hidden(CosmeticData.FX + i)) continue; // pieza con el efecto negado por el jugador
            final int fi = i;
            s.getAttributeModifiers().forEach(CosmeticData.SLOTS[i], (attr, mod) -> {
                ResourceLocation id = QolSkills.id("c" + fi + "/" + mod.id().getNamespace() + "/" + mod.id().getPath());
                AttributeInstance inst = sp.getAttribute(attr);
                if (inst == null || inst.hasModifier(id)) return;
                inst.addTransientModifier(new AttributeModifier(id, mod.amount(), mod.operation()));
                d.applied.add(Map.entry(attr, id));
            });
        }
    }

    /** Sin keepInventory la armadura cosmética cae como la normal (respeta Maldición de desaparición). */
    private static void drops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (sp.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        CosmeticData d = CosmeticData.get(sp);
        for (int i = 0; i < 4; i++) {
            ItemStack s = d.items.get(i);
            if (s.isEmpty()) continue;
            d.items.set(i, ItemStack.EMPTY);
            if (EnchantmentHelper.has(s, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) continue;
            e.getDrops().add(new ItemEntity(sp.level(), sp.getX(), sp.getY(), sp.getZ(), s));
        }
    }
}
