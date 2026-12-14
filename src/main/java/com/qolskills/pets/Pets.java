package com.qolskills.pets;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.qolskills.Net;
import com.qolskills.QolSkills;
import com.qolskills.skills.SkillEvents;
import com.qolskills.skills.SkillNode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Mascotas: cualquier animal (zorros, cabras, camellos, caballos, vacas, axolotes...) se domestica dándole su comida
 * hasta que salen corazones (hace falta la habilidad Domesticar). Las mascotas (también lobos, gatos, loros y caballos
 * domesticados a lo vanilla) son inmortales, no se pierden en el vacío, no atacan a jugadores ni a otras mascotas y
 * no desaparecen. El dueño, con shift + clic derecho, cambia nombre, color del collar y del nombre y ve vida y hambre.
 * /pet lista dónde están; /pet here las trae; /pet release las libera (con doble confirmación).
 */
public final class Pets {
    private static final DeferredRegister<AttachmentType<?>> ATT = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, QolSkills.MODID);
    public static final Supplier<AttachmentType<PetData>> PET = ATT.register("pet",
            () -> AttachmentType.builder(() -> PetData.NONE).serialize(PetData.CODEC).copyOnDeath().build());

    private static final TicketType<ChunkPos> TICKET = TicketType.create("qolskills_pet", Comparator.comparingLong(ChunkPos::toLong), 100);
    private static final int HUNGER_STEP = 3 * 60 * 20;

    private record Pending(UUID pet, UUID owner, ResourceKey<Level> dim, int[] tries) {}

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, Long> CONFIRM = new HashMap<>();   // mascota -> paso 1 confirmado (tick)

    private Pets() {}

    public static void register(IEventBus modBus) {
        ATT.register(modBus);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGHEST, Pets::damage);
        bus.addListener(EventPriority.HIGHEST, Pets::death);
        bus.addListener(Pets::target);
        bus.addListener(EventPriority.HIGH, Pets::interact);
        bus.addListener(Pets::tick);
        bus.addListener(Pets::serverTick);
        bus.addListener((EntityLeaveLevelEvent e) -> { if (!e.getLevel().isClientSide && isPet(e.getEntity())) index(e.getEntity()); });
        bus.addListener((net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) -> {
            if (e.getLevel().isClientSide || !(e.getEntity() instanceof Mob m) || m instanceof TamableAnimal) return;
            if (!(m instanceof Animal)) return;
            m.goalSelector.addGoal(0, new PetGoals.Stay(m));
            m.goalSelector.addGoal(1, new PetGoals.Follow(m));
        });

        bus.addListener((RegisterCommandsEvent e) -> commands(e));
    }

    // ------------------------------------------------------------ qué es una mascota

    public static UUID owner(Entity e) {
        PetData d = e.getExistingData(PET).orElse(null);
        if (d != null && !d.none()) return d.owner();
        if (e instanceof OwnableEntity o && o.getOwnerUUID() != null) return o.getOwnerUUID();
        return null;
    }

    public static boolean isPet(Entity e) { return e instanceof LivingEntity && owner(e) != null; }

    /** Quieta: las de vanilla (lobos, gatos, loros) con su "sentado"; las demás con el modo quieto del menú. */
    public static boolean sitting(Entity e) {
        if (e instanceof TamableAnimal t) return t.isOrderedToSit();
        PetData d = e.getExistingData(PET).orElse(null);
        return d != null && d.sit();
    }

    /** (Los collares se quitaron: solo nombre.) */
    static void sync(Entity e) {}

    private static PetData data(Entity e) {
        PetData d = e.getData(PET);
        if (d.none()) {
            UUID o = owner(e);
            if (o != null) {
                d = new PetData(o, e instanceof Wolf w ? w.getCollarColor().getId() : e instanceof Cat c ? c.getCollarColor().getId() : 14,
                        0xFFFFFF, 20, e.level().getGameTime(), false);
                e.setData(PET, d);
            }
        }
        return d;
    }

    private static void makePet(Mob m, Player p) {
        if (m instanceof TamableAnimal t) t.tame(p);
        else if (m instanceof AbstractHorse h) h.tameWithName(p);
        m.setData(PET, new PetData(p.getUUID(), 14, 0xFFFFFF, 20, m.level().getGameTime(), false));
        m.setPersistenceRequired();
        m.setTarget(null);
        index(m);
        sync(m);
    }

    // ------------------------------------------------------------ inmortales y dóciles

    private static void damage(LivingIncomingDamageEvent e) {
        if (e.getEntity().level().isClientSide || !isPet(e.getEntity())) return;
        e.setCanceled(true);
    }

    private static void death(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide || !isPet(e.getEntity())) return;
        e.setCanceled(true);
        e.getEntity().setHealth(Math.max(1f, e.getEntity().getMaxHealth() * 0.25f));
    }

    private static void target(LivingChangeTargetEvent e) {
        if (!isPet(e.getEntity())) return;
        LivingEntity t = e.getNewAboutToBeSetTarget();
        if (t instanceof Player || (t != null && isPet(t))) e.setCanceled(true);
    }

    private static void tick(EntityTickEvent.Post e) {
        Entity en = e.getEntity();
        if (en.level().isClientSide || !(en instanceof Mob m) || en.tickCount % 20 != 0 || !isPet(en)) return;
        m.setPersistenceRequired();
        if (en.getY() < en.level().getMinBuildHeight() - 8) rescue(m);   // el vacío no se las lleva
        if (!(m instanceof TamableAnimal) && !sitting(m) && !m.isLeashed() && !m.isPassenger() && !m.isVehicle()) {   // lejos (otra zona): con el dueño
            ServerPlayer o = PetGoals.owner(m);
            if (o != null && m.distanceToSqr(o) > 24 * 24) PetGoals.teleport(m, o);
        }
        PetData d = data(en);
        long now = en.level().getGameTime();
        if (now - d.hungerTime() >= HUNGER_STEP) en.setData(PET, d = d.withHunger(d.hunger() - 1, now));
        if (d.hunger() > 0 && en.tickCount % 200 == 0 && m.getHealth() < m.getMaxHealth()) m.heal(1);
        if (en.tickCount % 100 == 0) index(en);
    }

    private static void rescue(Mob m) {
        UUID o = owner(m);
        ServerPlayer p = o == null ? null : m.getServer().getPlayerList().getPlayer(o);
        m.setDeltaMovement(Vec3.ZERO);
        m.resetFallDistance();
        if (p != null) move(m, p);
        else {
            ServerLevel l = (ServerLevel) m.level();
            BlockPos s = l.getSharedSpawnPos();
            m.teleportTo(s.getX() + 0.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, s.getX(), s.getZ()), s.getZ() + 0.5);
        }
    }

    private static Entity move(Entity pet, ServerPlayer to) {
        pet.stopRiding();
        pet.ejectPassengers();
        if (pet.level() == to.level()) {
            pet.teleportTo(to.getX(), to.getY(), to.getZ());
            pet.resetFallDistance();
            return pet;
        }
        Entity n = pet.changeDimension(new DimensionTransition(to.serverLevel(), to.position(), Vec3.ZERO, to.getYRot(), 0, DimensionTransition.DO_NOTHING));
        if (n != null) n.resetFallDistance();
        return n;
    }

    private static void index(Entity e) {
        UUID o = owner(e);
        if (o == null || e.getServer() == null) return;
        PetIndex.get(e.getServer()).put(new PetIndex.Entry(e.getUUID(), o, e.getName().getString(),
                BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(), e.level().dimension().location(), e.blockPosition()));
    }

    // ------------------------------------------------------------ domesticar y menú

    private static void interact(PlayerInteractEvent.EntityInteract e) {
        Player p = e.getEntity();
        if (!(e.getTarget() instanceof Mob m) || e.getHand() != InteractionHand.MAIN_HAND) return;
        ItemStack st = p.getMainHandItem();
        // segundo jinete: subirse detrás de quien ya va en el caballo
        if (m instanceof AbstractHorse h && h.isTamed() && h.getPassengers().size() == 1 && !p.isPassenger() && !p.isShiftKeyDown()
                && !(st.isEmpty() ? false : h.isFood(st))) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!e.getLevel().isClientSide) p.startRiding(h);
            return;
        }
        if (e.getLevel().isClientSide) {   // que no haga otra cosa mientras el servidor decide
            return;
        }
        ServerPlayer sp = (ServerPlayer) p;
        UUID owner = owner(m);
        if (owner != null) {
            if (owner.equals(p.getUUID()) && p.isShiftKeyDown()) {   // menú de la mascota
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                open(sp, m);
                return;
            }
            if (m instanceof Animal a && !st.isEmpty() && a.isFood(st)) {   // comer: hambre y vida (y lo normal de vanilla)
                PetData d = data(m);
                m.setData(PET, d.withHunger(d.hunger() + 4, d.hungerTime()));
                m.heal(4);
            }
            return;
        }
        if (!(m instanceof Animal a) || a.isBaby() || st.isEmpty() || !a.isFood(st) || p.isShiftKeyDown()) return;
        if (!SkillEvents.has(p, SkillNode.TAME)) return;   // sin la habilidad: lo de siempre (criar)
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!p.getAbilities().instabuild) st.shrink(1);
        ServerLevel l = sp.serverLevel();
        if (l.random.nextInt(3) == 0) {
            makePet(m, p);
            l.sendParticles(ParticleTypes.HEART, m.getX(), m.getY() + m.getBbHeight() * 0.8, m.getZ(), 7, 0.4, 0.3, 0.4, 0.02);
            p.displayClientMessage(Component.translatable("qolskills.pet.tamed", m.getName()).withStyle(ChatFormatting.GREEN), true);
        } else l.sendParticles(ParticleTypes.SMOKE, m.getX(), m.getY() + m.getBbHeight() * 0.8, m.getZ(), 6, 0.3, 0.2, 0.3, 0.01);
    }

    private static void open(ServerPlayer p, Mob m) {
        PetData d = data(m);
        String name = m.hasCustomName() ? m.getCustomName().getString() : "";
        PacketDistributor.sendToPlayer(p, new Net.PetOpen(m.getId(), name, d.collar(), d.nameColor(), m.getHealth(), m.getMaxHealth(), d.hunger(),
                m instanceof AbstractHorse, sitting(m)));
    }

    private static Mob mine(ServerPlayer p, int id) {
        Entity e = p.level().getEntity(id);
        return e instanceof Mob m && p.getUUID().equals(owner(m)) && p.distanceToSqr(m) < 24 * 24 ? m : null;
    }

    public static void edit(ServerPlayer p, int id, String name, int collar, int nameColor) {
        Mob m = mine(p, id);
        if (m == null) return;
        collar = Math.floorMod(collar, 16);
        nameColor &= 0xFFFFFF;
        PetData d = data(m);
        m.setData(PET, d.withLook(collar, nameColor));
        name = name.strip();
        if (name.length() > 32) name = name.substring(0, 32);
        if (name.isEmpty()) { m.setCustomName(null); m.setCustomNameVisible(false); }
        else {
            m.setCustomName(Component.literal(name).withColor(nameColor));
            m.setCustomNameVisible(true);
        }
        index(m);
        sync(m);
    }

    public static void sit(ServerPlayer p, int id, boolean sit) {
        Mob m = mine(p, id);
        if (m == null) return;
        if (m instanceof TamableAnimal t) { t.setOrderedToSit(sit); t.setInSittingPose(sit); }
        else m.setData(PET, data(m).withSit(sit));
        m.getNavigation().stop();
    }

    public static void inventory(ServerPlayer p, int id) {
        if (mine(p, id) instanceof AbstractHorse h) h.openCustomInventoryScreen(p);
    }

    /** Vuelve a ser un animal salvaje. */
    public static void release(ServerPlayer p, Mob m) {
        if (m instanceof TamableAnimal t) { t.setTame(false, true); t.setOwnerUUID(null); t.setOrderedToSit(false); }
        if (m instanceof AbstractHorse h) { h.setTamed(false); h.setOwnerUUID(null); }
        m.removeData(PET);
        m.setCustomName(null);   // también pierde el nombre
        m.setCustomNameVisible(false);
        PetIndex.get(p.server).remove(m.getUUID());
        m.getNavigation().stop();
        sync(m);
        p.sendSystemMessage(Component.translatable("qolskills.pet.released", m.getName()).withStyle(ChatFormatting.GRAY));
    }

    public static void releaseById(ServerPlayer p, int id) {
        Mob m = mine(p, id);
        if (m != null) release(p, m);
    }

    // ------------------------------------------------------------ /pet

    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("pet")
                .executes(Pets::list)
                .then(Commands.literal("here").executes(c -> here(c, null))
                        .then(Commands.argument("name", StringArgumentType.greedyString()).suggests((c, b) -> SharedSuggestionProvider.suggest(names(c.getSource()), b))
                                .executes(c -> here(c, StringArgumentType.getString(c, "name")))))
                .then(Commands.literal("release").then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(names(c.getSource()), b))
                        .executes(c -> releaseCmd(c, StringArgumentType.getString(c, "name"))))));
    }

    private static List<String> names(CommandSourceStack s) {
        List<String> out = new ArrayList<>();
        if (s.getEntity() instanceof ServerPlayer p)
            for (PetIndex.Entry en : PetIndex.get(p.server).pets.values()) if (en.owner().equals(p.getUUID())) out.add(en.name());
        return out;
    }

    private static List<PetIndex.Entry> mine(ServerPlayer p) {
        List<PetIndex.Entry> out = new ArrayList<>();
        for (PetIndex.Entry en : PetIndex.get(p.server).pets.values()) if (en.owner().equals(p.getUUID())) out.add(en);
        return out;
    }

    private static int list(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        List<PetIndex.Entry> l = mine(p);
        if (l.isEmpty()) { p.sendSystemMessage(Component.translatable("qolskills.pet.none").withStyle(ChatFormatting.GRAY)); return 0; }
        p.sendSystemMessage(Component.translatable("qolskills.pet.list", l.size()).withStyle(ChatFormatting.GOLD));
        for (PetIndex.Entry en : l) {
            BlockPos b = en.pos();
            boolean same = p.level().dimension().location().equals(en.dim());
            String dist = same ? " (" + (int) Math.sqrt(p.blockPosition().distSqr(b)) + " m)" : "";
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation(en.type()));
            p.sendSystemMessage(Component.literal(" • ").append(Component.literal(en.name()).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(" (").append(type.getDescription()).append(") ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(b.getX() + " " + b.getY() + " " + b.getZ()).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" — " + en.dim() + dist).withStyle(ChatFormatting.GRAY)));
        }
        return l.size();
    }

    private static net.minecraft.resources.ResourceLocation ResourceLocation(String s) { return net.minecraft.resources.ResourceLocation.parse(s); }

    private static int here(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        int n = 0;
        for (PetIndex.Entry en : mine(p)) {
            if (name != null && !en.name().equalsIgnoreCase(name)) continue;
            ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, en.dim());
            PENDING.add(new Pending(en.pet(), p.getUUID(), dim, new int[]{0}));
            ServerLevel l = p.server.getLevel(dim);
            if (l != null) l.getChunkSource().addRegionTicket(TICKET, new ChunkPos(en.pos()), 2, new ChunkPos(en.pos()));
            n++;
        }
        if (n == 0) { c.getSource().sendFailure(Component.translatable("qolskills.pet.none")); return 0; }
        p.sendSystemMessage(Component.translatable("qolskills.pet.coming", n).withStyle(ChatFormatting.GREEN));
        return n;
    }

    /** Las mascotas en chunks sin cargar llegan cuando el chunk se carga (hasta 5 s). */
    private static void serverTick(ServerTickEvent.Post e) {
        MinecraftServer s = e.getServer();
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending pd = it.next();
            ServerPlayer p = s.getPlayerList().getPlayer(pd.owner());
            ServerLevel l = s.getLevel(pd.dim());
            if (p == null || l == null || ++pd.tries()[0] > 100) { it.remove(); continue; }
            Entity pet = l.getEntity(pd.pet());
            if (pet == null) continue;
            Entity moved = move(pet, p);
            if (moved != null) index(moved);
            it.remove();
        }
        if (s.getTickCount() % 200 == 0) CONFIRM.values().removeIf(t -> s.getTickCount() - t > 1200);
    }

    private static int releaseCmd(CommandContext<CommandSourceStack> c, String arg) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String name = arg;
        int step = 0;
        if (arg.endsWith(" !!")) { step = 2; name = arg.substring(0, arg.length() - 3); }
        else if (arg.endsWith(" !")) { step = 1; name = arg.substring(0, arg.length() - 2); }
        PetIndex.Entry found = null;
        for (PetIndex.Entry en : mine(p)) if (en.name().equalsIgnoreCase(name)) { found = en; break; }
        if (found == null) { c.getSource().sendFailure(Component.translatable("qolskills.pet.none")); return 0; }
        String cmd = "/pet release " + found.name();
        if (step == 0) {
            p.sendSystemMessage(Component.translatable("qolskills.pet.sure", found.name()).withStyle(ChatFormatting.YELLOW).append(" ")
                    .append(button("qolskills.pet.yes", cmd + " !", ChatFormatting.RED)));
            return 1;
        }
        if (step == 1) {
            CONFIRM.put(found.pet(), (long) p.server.getTickCount());
            p.sendSystemMessage(Component.translatable("qolskills.pet.very_sure", found.name()).withStyle(ChatFormatting.RED, ChatFormatting.BOLD).append(" ")
                    .append(button("qolskills.pet.very_yes", cmd + " !!", ChatFormatting.DARK_RED)));
            return 1;
        }
        if (!CONFIRM.containsKey(found.pet())) { c.getSource().sendFailure(Component.translatable("qolskills.pet.confirm_first")); return 0; }
        CONFIRM.remove(found.pet());
        ServerLevel l = p.server.getLevel(ResourceKey.create(Registries.DIMENSION, found.dim()));
        Entity pet = l == null ? null : l.getEntity(found.pet());
        if (!(pet instanceof Mob m)) { c.getSource().sendFailure(Component.translatable("qolskills.pet.far")); return 0; }
        release(p, m);
        return 1;
    }

    private static Component button(String key, String cmd, ChatFormatting col) {
        return Component.literal("[").append(Component.translatable(key)).append("]").withStyle(s -> s.withColor(col).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd)).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(cmd))));
    }
}
