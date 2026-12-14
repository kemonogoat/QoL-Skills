package com.qolskills.gear;

import com.mojang.serialization.Codec;
import com.qolskills.QolSkills;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Modificadores de calidad (como Tiered / Reforged), sin dependencias: armas, armaduras, escudos, arcos y
 * herramientas reciben al llegar a tu inventario (o al craftearlas) una calidad buena, normal o mala.
 * La calidad es un componente del ítem (se guarda con él: no se pierde al reiniciar) y los atributos se calculan
 * al vuelo. Se re-sortea en el yunque con un fragmento de amatista.
 */
public final class Tiers {
    public enum Kind { MELEE, RANGED, ARMOR, SHIELD, TOOL }

    public record Mod(Holder<Attribute> attr, double amount, Operation op) {}

    public record Tier(String id, Kind kind, int weight, int color, double arrowMul, List<Mod> mods) {
        public boolean common() { return id.equals("common"); }
    }

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, QolSkills.MODID);
    public static final Supplier<DataComponentType<String>> TIER = COMPONENTS.registerComponentType("tier",
            b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    private static final Map<Kind, List<Tier>> TIERS = new EnumMap<>(Kind.class);
    private static final int BAD = 0xFF6060, MEH = 0xA0A0A0, GOOD = 0x60E060, GREAT = 0x55B0FF, EPIC = 0xC070FF, LEGEND = 0xFFB020;

    private static void t(Kind k, String id, int w, int col, double arrow, Mod... m) {
        TIERS.computeIfAbsent(k, x -> new ArrayList<>()).add(new Tier(id, k, w, col, arrow, List.of(m)));
    }

    private static Mod m(Holder<Attribute> a, double v, Operation op) { return new Mod(a, v, op); }

    private static final Operation ADD = Operation.ADD_VALUE, MUL = Operation.ADD_MULTIPLIED_TOTAL;

    static {
        var dmg = Attributes.ATTACK_DAMAGE; var spd = Attributes.ATTACK_SPEED;
        t(Kind.MELEE, "broken", 6, BAD, 1, m(dmg, -0.15, MUL), m(spd, -0.10, MUL));
        t(Kind.MELEE, "dull", 10, MEH, 1, m(dmg, -0.08, MUL));
        t(Kind.MELEE, "common", 30, 0xFFFFFF, 1);
        t(Kind.MELEE, "sharp", 18, GOOD, 1, m(dmg, 0.08, MUL));
        t(Kind.MELEE, "swift", 12, GOOD, 1, m(spd, 0.10, MUL));
        t(Kind.MELEE, "heavy", 8, GREAT, 1, m(dmg, 0.15, MUL), m(spd, -0.08, MUL));
        t(Kind.MELEE, "deadly", 5, EPIC, 1, m(dmg, 0.12, MUL), m(spd, 0.06, MUL));
        t(Kind.MELEE, "legendary", 2, LEGEND, 1, m(dmg, 0.20, MUL), m(spd, 0.10, MUL), m(Attributes.ENTITY_INTERACTION_RANGE, 0.5, ADD));

        var arm = Attributes.ARMOR; var tough = Attributes.ARMOR_TOUGHNESS; var move = Attributes.MOVEMENT_SPEED; var kb = Attributes.KNOCKBACK_RESISTANCE;
        t(Kind.ARMOR, "cracked", 8, BAD, 1, m(arm, -1, ADD));
        t(Kind.ARMOR, "cumbersome", 8, MEH, 1, m(arm, 1, ADD), m(move, -0.03, MUL));
        t(Kind.ARMOR, "common", 30, 0xFFFFFF, 1);
        t(Kind.ARMOR, "sturdy", 15, GOOD, 1, m(tough, 1, ADD));
        t(Kind.ARMOR, "reinforced", 14, GOOD, 1, m(arm, 1, ADD));
        t(Kind.ARMOR, "light", 10, GREAT, 1, m(move, 0.03, MUL));
        t(Kind.ARMOR, "guarded", 6, EPIC, 1, m(arm, 1, ADD), m(kb, 0.05, ADD));
        t(Kind.ARMOR, "legendary", 2, LEGEND, 1, m(arm, 2, ADD), m(tough, 1, ADD), m(Attributes.MAX_HEALTH, 2, ADD));

        t(Kind.SHIELD, "splintered", 10, BAD, 1, m(move, -0.04, MUL));
        t(Kind.SHIELD, "common", 35, 0xFFFFFF, 1);
        t(Kind.SHIELD, "steady", 18, GOOD, 1, m(kb, 0.1, ADD));
        t(Kind.SHIELD, "bulwark", 8, EPIC, 1, m(arm, 2, ADD), m(kb, 0.1, ADD));
        t(Kind.SHIELD, "legendary", 2, LEGEND, 1, m(arm, 3, ADD), m(tough, 1, ADD), m(kb, 0.2, ADD));

        t(Kind.RANGED, "warped", 8, BAD, 0.85);
        t(Kind.RANGED, "common", 35, 0xFFFFFF, 1);
        t(Kind.RANGED, "taut", 18, GOOD, 1.10);
        t(Kind.RANGED, "precise", 8, EPIC, 1.20);
        t(Kind.RANGED, "legendary", 2, LEGEND, 1.35);

        var brk = Attributes.BLOCK_BREAK_SPEED;
        t(Kind.TOOL, "chipped", 10, BAD, 1, m(brk, -0.10, MUL));
        t(Kind.TOOL, "common", 35, 0xFFFFFF, 1);
        t(Kind.TOOL, "efficient", 16, GOOD, 1, m(brk, 0.10, MUL));
        t(Kind.TOOL, "quick", 8, EPIC, 1, m(brk, 0.18, MUL));
        t(Kind.TOOL, "legendary", 2, LEGEND, 1, m(brk, 0.25, MUL), m(Attributes.BLOCK_INTERACTION_RANGE, 0.5, ADD));
    }

    private Tiers() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(Tiers::attributes);
        bus.addListener(Tiers::tick);
        bus.addListener((PlayerEvent.ItemCraftedEvent e) -> {   // al craftear (también con shift: el ítem ya movido)
            roll(e.getCrafting(), e.getEntity().getRandom(), false);
            if (e.getEntity() instanceof ServerPlayer sp) rollAll(sp);
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Post e) -> {
            if (e.getPlayer() instanceof ServerPlayer sp) rollAll(sp);
        });
        bus.addListener(Tiers::arrow);
        bus.addListener(Tiers::anvil);
        bus.addListener((AnvilRepairEvent e) -> {
            if (e.getRight().is(Items.AMETHYST_SHARD) && kind(e.getOutput()) != null) roll(e.getOutput(), e.getEntity().getRandom(), true);
        });
    }

    /** Qué tipo de ítem es (o null si no lleva calidad). */
    public static Kind kind(ItemStack st) {
        if (st.isEmpty() || st.getMaxStackSize() > 1) return null;
        var it = st.getItem();
        if (it instanceof ArmorItem) return Kind.ARMOR;
        if (it instanceof ShieldItem || st.canPerformAction(ItemAbilities.SHIELD_BLOCK)) return Kind.SHIELD;
        if (it instanceof ProjectileWeaponItem) return Kind.RANGED;
        if (it instanceof SwordItem || it instanceof AxeItem || it instanceof TridentItem || it instanceof MaceItem) return Kind.MELEE;
        if (it instanceof DiggerItem) return Kind.TOOL;
        return null;
    }

    public static Tier tier(ItemStack st) {
        String id = st.get(TIER.get());
        Kind k = id == null ? null : kind(st);
        if (k == null) return null;
        for (Tier t : TIERS.get(k)) if (t.id().equals(id)) return t;
        return null;
    }

    /** Sortea una calidad (si no tiene, o siempre si force). */
    public static void roll(ItemStack st, RandomSource r, boolean force) {
        Kind k = kind(st);
        if (k == null || (!force && st.has(TIER.get()))) return;
        List<Tier> list = TIERS.get(k);
        int total = 0;
        for (Tier t : list) total += t.weight();
        int x = r.nextInt(total);
        for (Tier t : list) {
            if ((x -= t.weight()) < 0) { st.set(TIER.get(), t.id()); return; }
        }
    }

    /** Nombre con la calidad delante ("Espada de hierro" -> "Afilada Espada de hierro"). */
    public static Component name(ItemStack st, Component base) {
        if (st.has(DataComponents.CUSTOM_NAME)) return base;
        Tier t = tier(st);
        if (t == null || t.common()) return base;
        MutableComponent c = Component.translatable("qolskills.tier." + t.id()).withColor(t.color());
        return Component.translatable("qolskills.tier.format", c, base);
    }

    /** Color para el borde del slot (o -1). */
    public static int color(ItemStack st) {
        Tier t = tier(st);
        return t == null || t.common() ? -1 : t.color();
    }

    private static EquipmentSlotGroup group(ItemStack st, Kind k) {
        return switch (k) {
            case ARMOR -> EquipmentSlotGroup.bySlot(((ArmorItem) st.getItem()).getEquipmentSlot());
            case SHIELD -> EquipmentSlotGroup.HAND;
            default -> EquipmentSlotGroup.MAINHAND;
        };
    }

    private static void attributes(ItemAttributeModifierEvent e) {
        Tier t = tier(e.getItemStack());
        if (t == null || t.mods().isEmpty()) return;
        EquipmentSlotGroup g = group(e.getItemStack(), t.kind());
        int i = 0;
        for (Mod m : t.mods())
            e.addModifier(m.attr(), new AttributeModifier(QolSkills.id("tier_" + (i++) + "_" + g.getSerializedName()), m.amount(), m.op()), g);
    }

    /**
     * La calidad se decide cuando el objeto llega a tus manos (inventario o cursor), nunca antes: en cofres, botín y
     * en la casilla de resultado no se ve hasta que lo tomas.
     */
    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 4 != 0) return;
        rollAll(p);
    }

    private static void rollAll(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) return;
        var inv = p.getInventory();
        boolean changed = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && !st.has(TIER.get()) && kind(st) != null) { roll(st, p.getRandom(), false); changed = true; }
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (!carried.isEmpty() && !carried.has(TIER.get()) && kind(carried) != null) {
            roll(carried, p.getRandom(), false);
            p.containerMenu.setCarried(carried);
            changed = true;
        }
        if (changed) p.containerMenu.broadcastChanges();
    }

    private static void arrow(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide || !(e.getEntity() instanceof AbstractArrow a) || !(a.getOwner() instanceof Player)) return;
        ItemStack w = a.getWeaponItem();
        Tier t = w == null ? null : tier(w);
        if (t != null && t.arrowMul() != 1) a.setBaseDamage(a.getBaseDamage() * t.arrowMul());
    }

    /** Yunque: ítem con calidad + fragmento de amatista = otra calidad al azar (5 niveles). */
    private static void anvil(AnvilUpdateEvent e) {
        if (!e.getRight().is(Items.AMETHYST_SHARD) || kind(e.getLeft()) == null) return;
        ItemStack out = e.getLeft().copy();
        out.remove(TIER.get());
        e.setOutput(out);
        e.setCost(5);
        e.setMaterialCost(1);
    }
}
