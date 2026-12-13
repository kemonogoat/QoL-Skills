package com.qolskills.skills;

import com.qolskills.Net;
import com.qolskills.QolSkills;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Lado servidor del árbol de habilidades:
 * - Cada nodo se desbloquea con niveles de XP si ya tienes el anterior de su rama, y da su atributo.
 * - Los ítems piden cierta cantidad de nodos de una rama: sin ellos no se puede atacar, usar, minar ni llevar la armadura.
 */
public final class SkillEvents {
    private SkillEvents() {}

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(SkillEvents::attack);
        bus.addListener(SkillEvents::useItem);
        bus.addListener(SkillEvents::useBlock);
        bus.addListener(SkillEvents::useEntity);
        bus.addListener(SkillEvents::breakSpeed);
        bus.addListener(SkillEvents::breakBlock);
        bus.addListener(SkillEvents::tick);
        bus.addListener(SkillEvents::incoming);
        bus.addListener(SkillEvents::commands);
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> refresh(e.getEntity()));
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> refresh(e.getEntity()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> refresh(e.getEntity()));
    }

    /** C2S: desbloquear un nodo pagando niveles de experiencia. */
    public static void levelUp(ServerPlayer p, int idx) {
        if (idx < 0 || idx >= SkillNode.values().length) return;
        SkillNode n = SkillNode.values()[idx];
        SkillData d = SkillData.get(p);
        if (!d.available(n)) return;
        int cost = SkillConfig.cost(n);
        if (!p.isCreative()) {
            if (p.experienceLevel < cost) return;
            p.giveExperienceLevels(-cost);
        }
        d.nodes |= n.bit();
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
        refresh(p);
    }

    /** Manda los nodos al cliente y aplica los atributos. */
    public static void refresh(Player p) {
        if (!(p instanceof ServerPlayer sp)) return;
        bonuses(sp);
        PacketDistributor.sendToPlayer(sp, new Net.SkillSync(SkillData.get(sp).nodes));
    }

    private static ResourceLocation mod(SkillNode n) { return QolSkills.id("node_" + n.name().toLowerCase(java.util.Locale.ROOT)); }

    static void bonuses(Player p) {
        SkillData d = SkillData.get(p);
        for (SkillNode n : SkillNode.values()) {
            if (n.attr == null) continue;
            AttributeInstance in = p.getAttribute(n.attr);
            if (in == null) continue;
            if (d.has(n) && !n.root()) in.addOrUpdateTransientModifier(new AttributeModifier(mod(n), n.amount, n.op));
            else in.removeModifier(mod(n));
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static final java.util.Map<Player, long[]> DASH = new java.util.WeakHashMap<>();   // {último dash, inmune hasta}

    /** C2S: dash. Valida el tier y un tiempo mínimo; con Dash IV, inmunidad durante el impulso. */
    public static void dash(ServerPlayer p) {
        int t = SkillData.get(p).line("DASH");
        if (t <= 0 || p.isFallFlying()) return;
        long now = p.level().getGameTime();
        long[] st = DASH.computeIfAbsent(p, k -> new long[]{-1000, 0});
        if (now - st[0] < 30) return;
        st[0] = now;
        p.resetFallDistance();
        if (t >= 4) st[1] = now + com.qolskills.client.Stamina.DASH_TIME + 2;
        var v = p.getDeltaMovement();
        double l = Math.max(1e-4, v.horizontalDistance());
        PacketDistributor.sendToPlayersTrackingEntity(p, new Net.DashFx(p.getId(), (byte) t, (float) (v.x / l), (float) (v.z / l)));
    }

    public static boolean dashImmune(Player p) {
        long[] st = DASH.get(p);
        return st != null && p.level().getGameTime() <= st[1];
    }

    private static void incoming(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof Player p && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && dashImmune(p))
            e.setCanceled(true);
    }

    /** C2S: el jugador está agarrado a una pared o hizo un walljump (la caída no cuenta). */
    public static void grip(ServerPlayer p) { p.resetFallDistance(); }

    // ------------------------------------------------------------ bloqueos

    private static void deny(Player p, SkillNode miss) {
        if (p.level().isClientSide) return;
        p.displayClientMessage(Component.translatable("qolskills.need", Requirements.name(miss)).withColor(0xFF5555), true);
    }

    private static void attack(AttackEntityEvent e) {
        var miss = Requirements.missing(e.getEntity(), e.getEntity().getMainHandItem());
        if (miss != null) { e.setCanceled(true); deny(e.getEntity(), miss); }
    }

    private static void useItem(PlayerInteractEvent.RightClickItem e) {
        var miss = Requirements.missing(e.getEntity(), e.getItemStack());
        if (miss != null) { e.setCanceled(true); deny(e.getEntity(), miss); }
    }

    private static void useBlock(PlayerInteractEvent.RightClickBlock e) {
        if (Requirements.missing(e.getEntity(), e.getItemStack()) != null) e.setUseItem(TriState.FALSE);   // abrir cofres sí; usar el ítem no
    }

    private static void useEntity(PlayerInteractEvent.EntityInteract e) {
        var miss = Requirements.missing(e.getEntity(), e.getItemStack());
        if (miss != null) { e.setCanceled(true); deny(e.getEntity(), miss); }
    }

    private static void breakSpeed(PlayerEvent.BreakSpeed e) {
        if (Requirements.missing(e.getEntity(), e.getEntity().getMainHandItem()) != null) { e.setCanceled(true); return; }
        Altitude.breakSpeed(e);
    }

    private static void breakBlock(BlockEvent.BreakEvent e) {
        var miss = Requirements.missing(e.getPlayer(), e.getPlayer().getMainHandItem());
        if (miss != null) { e.setCanceled(true); deny(e.getPlayer(), miss); }
    }

    /** Armadura sin los nodos: se quita y vuelve al inventario (o cae al suelo si no cabe). */
    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0 || p.isCreative()) return;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!Requirements.isArmorSlot(slot)) continue;
            ItemStack st = p.getItemBySlot(slot);
            var miss = Requirements.missing(p, st);
            if (miss == null) continue;
            p.setItemSlot(slot, ItemStack.EMPTY);
            if (!p.getInventory().add(st)) p.drop(st, false);
            deny(p, miss);
        }
    }

    // ------------------------------------------------------------ /skills

    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("skills").requires(s -> s.hasPermission(2))
                .then(Commands.literal("all").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    SkillData.get(p).nodes = -1L;
                    refresh(p);
                    c.getSource().sendSuccess(() -> Component.literal("OK"), true);
                    return 1;
                })))
                .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    SkillData.get(p).nodes = 0;
                    refresh(p);
                    c.getSource().sendSuccess(() -> Component.literal("OK"), true);
                    return 1;
                }))));
    }
}
