package com.qolskills.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * - Animales que vuelven poco a poco: de vez en cuando aparece un grupito de los animales propios del bioma lejos de ti
 *   (nunca la misma cantidad ni en el mismo sitio), solo si por la zona quedan pocos.
 * - Cada zona (96x96 bloques) tiene una reserva: matar animales la gasta y, agotada, ahí no sale ninguno más hasta que
 *   se recupere (1 cada 10 min, se guarda con el mundo).
 * - Dar de comer a otro jugador: clic derecho en su cara (de cerca) con comida en la mano.
 */
public final class Wildlife {
    private static final int EVERY = 900, CAP = 10;

    private Wildlife() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Wildlife::tick);
        NeoForge.EVENT_BUS.addListener(Wildlife::feed);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> {
            if (e.getEntity() instanceof Animal a && e.getEntity().level() instanceof ServerLevel l
                    && e.getSource().getEntity() instanceof Player && !com.qolskills.pets.Pets.isPet(a))
                Stock.get(l).take(l, a.blockPosition(), 1);
        });
    }

    /** Reserva de animales por zona (se gasta cazando, se recupera con el tiempo). */
    static final class Stock extends net.minecraft.world.level.saveddata.SavedData {
        private static final int MAX = 6, MIN = -6, REGEN = 12000;
        private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap left = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        private final it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap time = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();

        static Stock get(ServerLevel l) {
            return l.getDataStorage().computeIfAbsent(new Factory<>(Stock::new, (t, r) -> load(t), null), "qolskills_wildlife");
        }

        private static long key(BlockPos p) { return (((long) Math.floorDiv(p.getX(), 96)) << 32) | (Math.floorDiv(p.getZ(), 96) & 0xFFFFFFFFL); }

        int left(ServerLevel l, BlockPos p) {
            long k = key(p), now = l.getGameTime();
            int v = left.getOrDefault(k, MAX);
            long t = time.getOrDefault(k, now);
            if (v < MAX && now - t >= REGEN) {
                int add = (int) Math.min(MAX - v, (now - t) / REGEN);
                v += add;
                left.put(k, v);
                time.put(k, t + (long) add * REGEN);
                setDirty();
            }
            return v;
        }

        void take(ServerLevel l, BlockPos p, int n) {
            long k = key(p);
            int v = left(l, p);
            if (v >= MAX) time.put(k, l.getGameTime());
            left.put(k, Math.max(MIN, v - n));
            setDirty();
        }

        @Override
        public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag t, net.minecraft.core.HolderLookup.Provider r) {
            var list = new net.minecraft.nbt.ListTag();
            for (var e : left.long2IntEntrySet()) {
                if (e.getIntValue() >= MAX) continue;
                var c = new net.minecraft.nbt.CompoundTag();
                c.putLong("k", e.getLongKey());
                c.putInt("v", e.getIntValue());
                c.putLong("t", time.getOrDefault(e.getLongKey(), 0L));
                list.add(c);
            }
            t.put("zones", list);
            return t;
        }

        private static Stock load(net.minecraft.nbt.CompoundTag t) {
            Stock s = new Stock();
            for (var x : t.getList("zones", 10)) {
                var c = (net.minecraft.nbt.CompoundTag) x;
                s.left.put(c.getLong("k"), c.getInt("v"));
                s.time.put(c.getLong("k"), c.getLong("t"));
            }
            return s;
        }
    }

    // ------------------------------------------------------------ animales

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSpectator() || (p.tickCount + p.getId() * 37) % EVERY != 0) return;
        ServerLevel l = p.serverLevel();
        if (!l.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
        RandomSource r = l.random;
        if (r.nextFloat() > 0.45f) return;
        double a = r.nextDouble() * Math.PI * 2, d = 32 + r.nextDouble() * 40;
        int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
        if (!l.hasChunkAt(new BlockPos(x, 0, z))) return;
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos base = new BlockPos(x, y, z);
        Stock stock = Stock.get(l);
        if (stock.left(l, base) <= 0) return;   // zona cazada: aquí ya no salen
        if (l.getEntitiesOfClass(Animal.class, new AABB(base).inflate(48, 32, 48)).size() >= CAP) return;
        var list = l.getBiome(base).value().getMobSettings().getMobs(MobCategory.CREATURE);
        var pick = list.getRandom(r);
        if (pick.isEmpty()) return;
        var data = pick.get();
        int n = Mth.clamp(data.minCount + r.nextInt(Math.max(1, data.maxCount - data.minCount + 1)), 1, 3);
        boolean spawned = false;
        for (int i = 0; i < n; i++) {
            int px = x + r.nextInt(9) - 4, pz = z + r.nextInt(9) - 4;
            BlockPos pos = new BlockPos(px, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz), pz);
            if (!SpawnPlacements.isSpawnPositionOk(data.type, l, pos)
                    || !SpawnPlacements.checkSpawnRules(data.type, l, MobSpawnType.NATURAL, pos, r)) continue;
            var ent = data.type.create(l);
            if (!(ent instanceof Mob m)) continue;
            m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, r.nextFloat() * 360f, 0);
            if (!l.noCollision(m)) continue;
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
            l.addFreshEntityWithPassengers(m);
            spawned = true;
        }
        if (spawned) stock.take(l, base, 1);
    }

    // ------------------------------------------------------------ dar de comer

    private static void feed(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!(e.getTarget() instanceof Player target) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        Player p = e.getEntity();
        ItemStack st = p.getMainHandItem();
        var food = st.getFoodProperties(target);
        if (food == null || p.distanceToSqr(target) > 3 * 3) return;
        if (e.getLocalPos().y < target.getBbHeight() * 0.7) return;   // en la cara
        if (!target.canEat(food.canAlwaysEat())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide) return;
        ItemStack one = p.getAbilities().instabuild ? st.copyWithCount(1) : st.split(1);
        ItemStack left = target.eat(e.getLevel(), one);
        if (!left.isEmpty() && left != one && !p.getAbilities().instabuild) p.getInventory().placeItemBackInInventory(left);   // cuencos, botellas...
        e.getLevel().playSound(null, target.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.8f, 1f);
    }
}
