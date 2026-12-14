package com.qolskills.gear;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Linterna (servidor):
 * - Encendida y con batería gasta energía poco a poco (en la mano o en el cinturón de Curios).
 * - Luz de verdad (compatible con shaders y con el spawn de mobs): bloques de luz invisibles a lo largo del haz, fuertes
 *   cerca y cada vez más débiles; a 10 bloques ya no alumbra. Se quitan al apagarla, moverla o desconectarte.
 * - Los monstruos no pueden aparecer dentro del haz (sí detrás o donde no alumbra).
 */
public final class Flashlights {
    public static final double RANGE = 10;

    /** Haz activo de un jugador: origen y dirección. */
    public record Beam(ResourceKey<Level> dim, Vec3 from, Vec3 dir) {}

    private static final Map<UUID, Beam> BEAMS = new HashMap<>();
    private static final Map<UUID, Set<BlockPos>> PLACED = new HashMap<>();
    private static final Map<UUID, ResourceKey<Level>> PLACED_DIM = new HashMap<>();

    private Flashlights() {}

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(Flashlights::tick);
        bus.addListener(Flashlights::spawn);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> clear(e.getEntity()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> clear(e.getEntity()));
        bus.addListener((ServerStoppingEvent e) -> {
            for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) clear(p);
        });
    }

    /** Linterna encendida del jugador: mano principal, secundaria o cinturón (Curios). belt[0] = está en el cinturón. */
    public static ItemStack active(Player p, boolean[] belt) {
        if (Gear.lit(p.getMainHandItem())) return p.getMainHandItem();
        if (Gear.lit(p.getOffhandItem())) return p.getOffhandItem();
        ItemStack c = Curios.find(p, Gear::lit);
        if (!c.isEmpty() && belt != null) belt[0] = true;
        return c;
    }

    /** Origen y dirección del haz (en la mano: hacia donde miras; en el cinturón: hacia delante del cuerpo, algo abajo). */
    public static Vec3[] ray(Player p, boolean belt, float pt) {
        if (belt) {
            float yaw = (float) Math.toRadians(p.yBodyRotO + (p.yBodyRot - p.yBodyRotO) * pt), pitch = (float) Math.toRadians(12);
            Vec3 dir = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
            return new Vec3[]{p.getPosition(pt).add(0, 0.85, 0).add(dir.scale(0.3)), dir};
        }
        Vec3 dir = p.getViewVector(pt);
        return new Vec3[]{p.getEyePosition(pt).add(0, -0.25, 0), dir};
    }

    private static int level(double d) { return (int) Math.round(15 * Math.pow(Math.max(0, 1 - d / RANGE), 0.9)); }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean[] belt = {false};
        ItemStack st = p.isAlive() && !p.isSpectator() ? active(p, belt) : ItemStack.EMPTY;
        if (st.isEmpty()) {
            if (BEAMS.remove(p.getUUID()) != null || PLACED.containsKey(p.getUUID())) clear(p);
            return;
        }
        if (p.tickCount % 20 == 0 && !p.isCreative()) {   // gasto lento (cada segundo)
            int left = Math.max(0, Gear.energy(st) - Gear.DRAIN * 20);
            st.set(Gear.ENERGY.get(), left);
            if (left == 0) st.set(Gear.ON.get(), false);
        }
        Vec3[] r = ray(p, belt[0], 1f);
        BEAMS.put(p.getUUID(), new Beam(p.level().dimension(), r[0], r[1]));
        if (p.tickCount % 2 == 0) lights(p, r[0], r[1]);
    }

    /** Coloca hasta 3 bloques de luz a lo largo del haz y quita los que ya no tocan. */
    private static void lights(ServerPlayer p, Vec3 from, Vec3 dir) {
        ServerLevel lv = p.serverLevel();
        Vec3 to = from.add(dir.scale(RANGE));
        var hit = lv.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double len = hit.getType() == HitResult.Type.MISS ? RANGE : hit.getLocation().distanceTo(from);
        Map<BlockPos, Integer> want = new HashMap<>();
        for (double d : new double[]{2.0, len * 0.55, len - 0.6}) {
            if (d < 1.2 || d >= RANGE - 0.5) continue;
            int l = level(d);
            if (l <= 0) continue;
            BlockPos bp = BlockPos.containing(from.add(dir.scale(d)));
            want.merge(bp, l, Math::max);
        }
        Set<BlockPos> old = PLACED.getOrDefault(p.getUUID(), Set.of());
        Set<BlockPos> now = new HashSet<>();
        for (var en : want.entrySet()) {
            BlockPos bp = en.getKey();
            var s = lv.getBlockState(bp);
            boolean ours = s.is(Blocks.LIGHT) && (old.contains(bp) || owned(bp, p.getUUID()));
            if (!s.isAir() && !ours) continue;
            var ns = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, en.getValue());
            if (s != ns) lv.setBlock(bp, ns, 2);
            now.add(bp);
        }
        for (BlockPos bp : old) if (!now.contains(bp)) remove(lv, bp, p.getUUID());
        PLACED.put(p.getUUID(), now);
        PLACED_DIM.put(p.getUUID(), lv.dimension());
    }

    private static boolean owned(BlockPos bp, UUID except) {
        for (var en : PLACED.entrySet()) if (!en.getKey().equals(except) && en.getValue().contains(bp)) return true;
        return false;
    }

    private static void remove(ServerLevel lv, BlockPos bp, UUID owner) {
        if (owned(bp, owner)) return;   // otro jugador también alumbra aquí
        if (lv.getBlockState(bp).is(Blocks.LIGHT)) lv.setBlock(bp, Blocks.AIR.defaultBlockState(), 2);
    }

    private static void clear(Player p) {
        BEAMS.remove(p.getUUID());
        Set<BlockPos> s = PLACED.remove(p.getUUID());
        ResourceKey<Level> dim = PLACED_DIM.remove(p.getUUID());
        if (s == null || dim == null || p.getServer() == null) return;
        ServerLevel lv = p.getServer().getLevel(dim);
        if (lv != null) for (BlockPos bp : s) remove(lv, bp, p.getUUID());
    }

    /** ¿Está este punto dentro de algún haz? (cono que se abre hasta ~2 bloques de radio a 10 bloques) */
    public static boolean inBeam(Level lv, Vec3 pos) {
        for (Beam b : BEAMS.values()) {
            if (b.dim != lv.dimension()) continue;
            Vec3 v = pos.subtract(b.from);
            double along = v.dot(b.dir);
            if (along < 0 || along > RANGE) continue;
            double side = v.subtract(b.dir.scale(along)).length();
            if (side <= 1.0 + along * 0.22) return true;
        }
        return false;
    }

    private static void spawn(MobSpawnEvent.PositionCheck e) {
        if (BEAMS.isEmpty() || e.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        if (inBeam(e.getEntity().level(), e.getEntity().position().add(0, 0.5, 0))) e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    public static List<Beam> beams() { return new ArrayList<>(BEAMS.values()); }
}
