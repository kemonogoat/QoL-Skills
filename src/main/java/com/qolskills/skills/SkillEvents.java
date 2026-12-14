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
        bus.addListener(SkillEvents::xp);
        bus.addListener(SkillEvents::tame);
        bus.addListener(SkillEvents::commands);
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            Player p = e.getEntity();
            refresh(p);
            // vanilla recorta la vida al cargar (antes de que existan los corazones extra): se restaura la guardada
            var tag = p.getPersistentData();
            if (tag.contains("qolskills_hp")) p.setHealth(Math.min(p.getMaxHealth(), tag.getFloat("qolskills_hp")));
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity().isAlive()) e.getEntity().getPersistentData().putFloat("qolskills_hp", e.getEntity().getHealth());
        });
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

    /** Duración del dash IV en ticks (más largo que el normal: más tiempo inmune). */
    public static final int DASH_TIME_IV = 13;

    /** C2S: dash. Valida el tier y un tiempo mínimo; con Dash IV, inmunidad durante el impulso. */
    public static void dash(ServerPlayer p) {
        int t = SkillData.get(p).line("DASH");
        if (t <= 0 || p.isFallFlying()) return;
        long now = p.level().getGameTime();
        long[] st = DASH.computeIfAbsent(p, k -> new long[]{-1000, 0});
        if (now - st[0] < 30) return;
        st[0] = now;
        p.resetFallDistance();
        Altitude.markDash(p);
        if (t >= 4) st[1] = now + DASH_TIME_IV + 2;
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

    // ------------------------------------------------------------ magia

    /** Multiplicador de XP (Magia: XP I-III = x1.1, x1.25, x1.5). */
    public static float xpMul(Player p) {
        return switch (SkillData.get(p).line("XP")) { case 1 -> 1.1f; case 2 -> 1.25f; case 3 -> 1.5f; default -> 1f; };
    }

    /** Pasivo: XP por nivel pasado el 30 (vanilla 9 por nivel, aquí 5). */
    public static final int XP_PER_LEVEL_ABOVE_30 = 5;

    /**
     * Pasivo: penalización del yunque por uso. Vanilla la duplica (0, 1, 3, 7, 15, 31...) y a los 40 niveles se acaba.
     * Aquí crece en cuadrado (0, 1, 2, 5, 8, 13, 18, 25, 32...): menos al principio, pero sin límite y cada vez más cara.
     */
    public static int nextRepairCost(int cur) {
        int n = 0;
        while ((n * n + 1) / 2 < cur) n++;
        return ((n + 1) * (n + 1) + 1) / 2;
    }

    public static boolean has(Player p, SkillNode n) { return p.isCreative() || SkillData.get(p).has(n); }

    /** Mesa de encantamientos: libros (Libros I) y opciones de nivel 30 (Libros II). Devuelve el nodo que falta o null. */
    public static SkillNode enchantBlock(Player p, ItemStack item, int cost) {
        if (item.is(net.minecraft.world.item.Items.BOOK) && !has(p, SkillNode.BOOK_1)) return SkillNode.BOOK_1;
        if (cost >= 30 && !has(p, SkillNode.BOOK_2)) return SkillNode.BOOK_2;
        return null;
    }

    public static void denyAny(Player p, SkillNode miss) {
        p.displayClientMessage(Component.translatable("qolskills.need", Requirements.name(miss)).withColor(0xFF5555), true);
    }

    private static void tame(net.neoforged.neoforge.event.entity.living.AnimalTameEvent e) {
        if (!has(e.getTamer(), SkillNode.TAME)) { e.setCanceled(true); deny(e.getTamer(), SkillNode.TAME); }
    }

    private static final java.util.Map<Player, float[]> XP_FRAC = new java.util.WeakHashMap<>();

    private static void xp(net.neoforged.neoforge.event.entity.player.PlayerXpEvent.XpChange e) {
        if (e.getAmount() <= 0 || e.getEntity().level().isClientSide) return;
        float m = xpMul(e.getEntity());
        if (m <= 1f) return;
        float[] fr = XP_FRAC.computeIfAbsent(e.getEntity(), k -> new float[1]);
        float v = e.getAmount() * m + fr[0];
        int out = (int) v;
        fr[0] = v - out;
        e.setAmount(out);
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
        if (e.getLevel().getBlockState(e.getPos()).getBlock() instanceof net.minecraft.world.level.block.EnchantingTableBlock
                && !e.getEntity().isCreative() && !SkillData.get(e.getEntity()).has(SkillNode.ENCHANT)) {   // mesa de encantamientos
            e.setCanceled(true);
            deny(e.getEntity(), SkillNode.ENCHANT);
            return;
        }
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
        if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % 40 == 0 && sp.isAlive())
            sp.getPersistentData().putFloat("qolskills_hp", sp.getHealth());   // por si el servidor se cae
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
        for (String root : new String[]{"skilltree", "skills"}) {
            e.getDispatcher().register(Commands.literal(root).requires(s -> s.hasPermission(2))
                    .then(Commands.literal("max").then(Commands.argument("player", EntityArgument.players()).executes(c -> set(c, -1L))))
                    .then(Commands.literal("all").then(Commands.argument("player", EntityArgument.players()).executes(c -> set(c, -1L))))
                    .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.players()).executes(c -> set(c, 0L)))));
        }
    }

    private static int set(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, long v)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var ps = EntityArgument.getPlayers(c, "player");
        for (ServerPlayer p : ps) {
            SkillData.get(p).nodes = v;
            refresh(p);
        }
        c.getSource().sendSuccess(() -> Component.translatable(v == 0 ? "qolskills.cmd.reset" : "qolskills.cmd.max", ps.size()), true);
        return ps.size();
    }

}
