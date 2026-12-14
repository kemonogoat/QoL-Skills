package com.qolskills.revive;

import com.qolskills.Net;
import com.qolskills.QolSkills;
import com.qolskills.gear.Curios;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Derribo y cadáveres.
 * - Al morir quedas derribado 100 s (aunque estés solo: puede entrar alguien): tirado, sin moverte ni hacer nada, sin recibir daño.
 *   Otro jugador te revive manteniendo clic derecho sobre ti 5 s: te levantas con 1 corazón y sin efectos.
 * - Si nadie llega (o te desconectas, o caes al vacío), mueres de verdad: tu cuerpo queda con TODOS tus ítems
 *   (inventario, armadura, mano secundaria y Curios) y la XP se pierde. Cualquiera puede abrirlo y "Transferir":
 *   cada ítem vuelve al mismo slot si está libre, si no a un hueco libre del inventario, si no se queda en el cuerpo.
 */
public final class Revive {
    public static final int DOWN_TICKS = 100 * 20, REVIVE_TICKS = 5 * 20;

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, QolSkills.MODID);
    public static final Supplier<EntityType<Corpse>> CORPSE = ENTITIES.register("corpse", () -> EntityType.Builder.<Corpse>of(Corpse::new, MobCategory.MISC)
            .sized(1.0f, 0.45f).fireImmune().clientTrackingRange(10).updateInterval(10).build("corpse"));

    private static final ResourceLocation MOD = QolSkills.id("downed");

    private static final class State {
        int left = DOWN_TICKS;
        DamageSource src;
        UUID reviver;
        int progress;
        long last;
    }

    private static final Map<UUID, State> DOWN = new HashMap<>();
    private static final Set<UUID> FINISHING = new HashSet<>();

    /** Lado cliente: el jugador local está derribado. */
    public static boolean clientDowned;

    private Revive() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOW, Revive::death);
        bus.addListener(EventPriority.HIGHEST, Revive::damage);
        bus.addListener(Revive::tick);
        bus.addListener(Revive::interact);
        bus.addListener(Revive::xp);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && DOWN.containsKey(p.getUUID())) finish(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) clear(p);
        });
        // derribado: no puedes hacer nada
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> { if (downed(e.getEntity())) e.setCanceled(true); });
        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> { if (downed(e.getEntity())) e.setCanceled(true); });
        bus.addListener((PlayerInteractEvent.LeftClickBlock e) -> { if (downed(e.getEntity())) e.setCanceled(true); });
        bus.addListener((AttackEntityEvent e) -> { if (downed(e.getEntity())) e.setCanceled(true); });
        bus.addListener((PlayerEvent.BreakSpeed e) -> { if (downed(e.getEntity())) e.setCanceled(true); });
    }

    public static boolean downed(Player p) {
        return p.level().isClientSide ? clientDowned && isLocal(p) : DOWN.containsKey(p.getUUID());
    }

    private static boolean isLocal(Player p) {
        return p.getClass().getSimpleName().equals("LocalPlayer");
    }

    private static boolean outOfWorld(DamageSource src) { return src.is(DamageTypes.FELL_OUT_OF_WORLD); }

    // ------------------------------------------------------------ muerte

    private static void death(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isCanceled()) return;
        UUID id = p.getUUID();
        if (!FINISHING.contains(id)) {
            if (DOWN.containsKey(id)) {   // ya derribado: no debería pasar (es inmune), pero por si acaso
                e.setCanceled(true);
                p.setHealth(1f);
                return;
            }
            if (canDown(p, e.getSource())) {
                e.setCanceled(true);
                down(p, e.getSource());
                return;
            }
        }
        // muerte de verdad
        DOWN.remove(id);
        clear(p);
        boolean keep = p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        if (!keep && !outOfWorld(e.getSource()) && !p.isSpectator()) corpse(p);
    }

    private static boolean canDown(ServerPlayer p, DamageSource src) {
        if (p.isCreative() || p.isSpectator() || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return true;   // también solo: puede que alguien entre y te salve
    }

    private static void down(ServerPlayer p, DamageSource src) {
        State st = new State();
        st.src = src;
        DOWN.put(p.getUUID(), st);
        p.setHealth(1f);
        p.stopUsingItem();
        p.clearFire();
        p.setForcedPose(Pose.SWIMMING);
        p.setPose(Pose.SWIMMING);
        var sp = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (sp != null && !sp.hasModifier(MOD)) sp.addTransientModifier(new AttributeModifier(MOD, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        var jp = p.getAttribute(Attributes.JUMP_STRENGTH);
        if (jp != null && !jp.hasModifier(MOD)) jp.addTransientModifier(new AttributeModifier(MOD, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        PacketDistributor.sendToPlayer(p, new Net.Downed(true));
        p.server.getPlayerList().broadcastSystemMessage(
                Component.translatable("qolskills.revive.downed", p.getDisplayName(), DOWN_TICKS / 20).withStyle(ChatFormatting.RED), false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1f, 0.6f);
    }

    /** Quita el estado de derribado (pose, lentitud, cliente). */
    private static void clear(ServerPlayer p) {
        var sp = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (sp != null) sp.removeModifier(MOD);
        var jp = p.getAttribute(Attributes.JUMP_STRENGTH);
        if (jp != null) jp.removeModifier(MOD);
        if (p.getForcedPose() == Pose.SWIMMING) p.setForcedPose(null);
        if (p.connection != null) PacketDistributor.sendToPlayer(p, new Net.Downed(false));
    }

    /** Rendirse (botón en el menú de pausa estando derribado). */
    public static void giveUp(ServerPlayer p) {
        if (DOWN.containsKey(p.getUUID())) finish(p);
    }

    /** Se acabó el tiempo: muere de verdad. */
    private static void finish(ServerPlayer p) {
        State st = DOWN.remove(p.getUUID());
        DamageSource src = st != null && st.src != null ? st.src : p.damageSources().generic();
        clear(p);
        FINISHING.add(p.getUUID());
        try {
            p.setHealth(0f);
            p.die(src);
        } finally {
            FINISHING.remove(p.getUUID());
        }
    }

    private static void revive(ServerPlayer p, ServerPlayer by) {
        DOWN.remove(p.getUUID());
        clear(p);
        p.removeAllEffects();
        p.clearFire();
        p.setHealth(2f);   // 1 corazón
        p.invulnerableTime = 20;
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.4f);
        p.server.getPlayerList().broadcastSystemMessage(
                Component.translatable("qolskills.revive.revived", p.getDisplayName(), by.getDisplayName()).withStyle(ChatFormatting.GREEN), false);
    }

    private static void damage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !DOWN.containsKey(p.getUUID())) return;
        e.setCanceled(true);
        if (e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {   // vacío, /kill
            State st = DOWN.get(p.getUUID());
            st.src = e.getSource();
            finish(p);
        }
    }

    private static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        long now = server.getTickCount();
        for (Iterator<Map.Entry<UUID, State>> it = DOWN.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            if (p == null || !p.isAlive()) { it.remove(); continue; }
        }
        for (UUID id : new ArrayList<>(DOWN.keySet())) {
            State st = DOWN.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (st == null || p == null) continue;
            p.setForcedPose(Pose.SWIMMING);
            if (p.getHealth() < 1f) p.setHealth(1f);
            if (st.reviver != null && now - st.last > 8) {   // soltó el clic
                ServerPlayer r = server.getPlayerList().getPlayer(st.reviver);
                if (r != null) r.displayClientMessage(Component.empty(), true);
                st.reviver = null;
                st.progress = 0;
            }
            if (--st.left <= 0) { finish(p); continue; }
            if (st.left % 20 == 0 && st.reviver == null)
                p.displayClientMessage(Component.translatable("qolskills.revive.waiting", st.left / 20).withStyle(ChatFormatting.RED), true);
        }
    }

    /** Mantener clic derecho sobre un jugador derribado (el cliente repite la interacción cada 4 ticks). */
    private static void interact(PlayerInteractEvent.EntityInteract e) {
        Player who = e.getEntity();
        if (downed(who)) { e.setCanceled(true); return; }
        if (!(e.getTarget() instanceof Player target)) return;
        if (e.getLevel().isClientSide) {   // que no use el ítem de la mano mientras revive
            if (target.getPose() == Pose.SWIMMING && !target.isInWater()) { e.setCanceled(true); e.setCancellationResult(InteractionResult.SUCCESS); }
            return;
        }
        State st = DOWN.get(target.getUUID());
        if (st == null || !(who instanceof ServerPlayer r) || !(target instanceof ServerPlayer t)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        long now = r.server.getTickCount();
        if (!r.getUUID().equals(st.reviver) || now - st.last > 8) { st.reviver = r.getUUID(); st.progress = 0; }
        else st.progress += (int) Math.min(6, now - st.last);
        st.last = now;
        int pct = Math.min(100, st.progress * 100 / REVIVE_TICKS);
        Component bar = Component.literal("■".repeat(pct / 10)).withStyle(ChatFormatting.GREEN)
                .append(Component.literal("■".repeat(10 - pct / 10)).withStyle(ChatFormatting.DARK_GRAY));
        r.displayClientMessage(Component.translatable("qolskills.revive.reviving", t.getDisplayName()).append(" ").append(bar), true);
        t.displayClientMessage(Component.translatable("qolskills.revive.being", r.getDisplayName()).append(" ").append(bar), true);
        if (st.progress >= REVIVE_TICKS) revive(t, r);
    }

    private static void xp(LivingExperienceDropEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY))
            e.setDroppedExperience(0);   // la experiencia se pierde
    }

    // ------------------------------------------------------------ cadáver

    private static boolean vanishes(ItemStack st) { return EnchantmentHelper.has(st, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP); }

    private static void corpse(ServerPlayer p) {
        Corpse c = Corpse.of(p);
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) continue;
            if (!vanishes(st)) c.items.add(new Corpse.Entry(0, "", i, st.copy()));
            inv.setItem(i, ItemStack.EMPTY);
        }
        for (var en : Curios.slots(p).entrySet()) {
            for (int k = 0; k < 2; k++) {
                var h = en.getValue()[k];
                if (h == null) continue;
                for (int j = 0; j < h.getSlots(); j++) {
                    ItemStack st = h.getStackInSlot(j);
                    if (st.isEmpty()) continue;
                    if (!vanishes(st)) c.items.add(new Corpse.Entry(1 + k, en.getKey(), j, st.copy()));
                    h.setStackInSlot(j, ItemStack.EMPTY);
                }
            }
        }
        if (!c.items.isEmpty()) p.level().addFreshEntity(c);
    }

    public static void open(ServerPlayer p, Corpse c) {
        List<ItemStack> list = new ArrayList<>();
        for (Corpse.Entry en : c.items) list.add(en.stack());
        PacketDistributor.sendToPlayer(p, new Net.CorpseOpen(c.getId(), c.ownerName(), list));
    }

    public static void transfer(ServerPlayer p, int id) {
        if (!(p.level().getEntity(id) instanceof Corpse c) || c.isRemoved() || p.distanceToSqr(c) > 64 || downed(p)) return;
        Inventory inv = p.getInventory();
        var cur = Curios.slots(p);
        for (Iterator<Corpse.Entry> it = c.items.iterator(); it.hasNext(); ) {
            Corpse.Entry en = it.next();
            ItemStack st = en.stack().copy();
            boolean placed = false;
            if (en.kind() == 0) {
                if (en.index() < inv.getContainerSize() && inv.getItem(en.index()).isEmpty()) { inv.setItem(en.index(), st); placed = true; }
            } else {
                var hs = cur.get(en.slot());
                var h = hs == null ? null : hs[en.kind() - 1];
                if (h != null && en.index() < h.getSlots() && h.getStackInSlot(en.index()).isEmpty()) { h.setStackInSlot(en.index(), st); placed = true; }
            }
            if (!placed) {   // su slot está ocupado: cualquier hueco libre del inventario
                for (int i = 0; i < inv.items.size(); i++)
                    if (inv.items.get(i).isEmpty()) { inv.items.set(i, st); placed = true; break; }
            }
            if (placed) it.remove();
        }
        inv.setChanged();
        p.inventoryMenu.broadcastChanges();
        p.level().playSound(null, c.blockPosition(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 1f, 1f);
        open(p, c);
    }
}
