package com.qolskills.world;

import com.mojang.serialization.Codec;
import com.qolskills.QolSkills;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Tala de árboles: con un hacha (sin agacharte), al romper un tronco de un árbol natural cae todo lo que hay encima.
 * Tarda un poco más cuanto más grande es el árbol y el hacha se gasta 1 por tronco.
 * - Solo árboles naturales (del mundo o de mods): los troncos que pone un jugador se apuntan en el chunk y no cuentan.
 * - No salta al árbol de al lado: solo sube desde el tronco roto, no se aleja más de 7 bloques en horizontal, solo el
 *   mismo tipo de tronco y no entra en troncos que tienen tierra debajo (la base de otro árbol).
 */
public final class Timber {
    private static final DeferredRegister<AttachmentType<?>> ATT = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, QolSkills.MODID);
    /** Troncos puestos por jugadores en este chunk (BlockPos.asLong). Se guarda con el chunk. */
    public static final Supplier<AttachmentType<List<Long>>> PLACED = ATT.register("placed_logs",
            () -> AttachmentType.<List<Long>>builder(() -> new ArrayList<>()).serialize(Codec.LONG.listOf().xmap(ArrayList::new, l -> l)).build());

    private static final int MAX = 256, RADIUS = 7;

    private Timber() {}

    public static void register(IEventBus modBus) {
        ATT.register(modBus);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getEntity() instanceof Player && e.getPlacedBlock().is(BlockTags.LOGS) && e.getLevel() instanceof Level l) mark(l, e.getPos(), true);
        });
        bus.addListener(Timber::onBreak);
        bus.addListener(Timber::speed);
    }

    private static void mark(Level l, BlockPos pos, boolean placed) {
        if (l.isClientSide) return;
        LevelChunk c = l.getChunkAt(pos);
        List<Long> list = c.getData(PLACED);
        long k = pos.asLong();
        boolean changed = placed ? !list.contains(k) && list.add(k) : list.remove(k);
        if (changed) {
            c.setData(PLACED, list);
            c.setUnsaved(true);
        }
    }

    private static boolean placed(Level l, BlockPos pos) {
        if (l.isClientSide) return false;   // el cliente no lo sabe: calcula de más (más lento), nunca de menos
        return l.getChunkAt(pos).getData(PLACED).contains(pos.asLong());
    }

    private static boolean axe(Player p) {
        ItemStack st = p.getMainHandItem();
        return !st.isEmpty() && st.canPerformAction(ItemAbilities.AXE_DIG);
    }

    /** Troncos del árbol por encima de start (sin incluirlo), o null si no parece un árbol natural. */
    static List<BlockPos> tree(Level l, BlockPos start, BlockState st) {
        if (!st.is(BlockTags.LOGS) || placed(l, start)) return null;
        Block kind = st.getBlock();
        List<BlockPos> out = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        q.add(start);
        seen.add(start.asLong());
        int leaves = 0;
        while (!q.isEmpty() && out.size() < MAX) {
            BlockPos p = q.poll();
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = 0; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos n = p.offset(dx, dy, dz);
                        if (n.getY() < start.getY() || Math.abs(n.getX() - start.getX()) > RADIUS || Math.abs(n.getZ() - start.getZ()) > RADIUS) continue;
                        if (!seen.add(n.asLong())) continue;
                        BlockState ns = l.getBlockState(n);
                        if (ns.getBlock() instanceof LeavesBlock && !ns.getValue(LeavesBlock.PERSISTENT)) { leaves++; continue; }
                        if (ns.getBlock() != kind || placed(l, n)) continue;
                        if (n.getY() <= start.getY() + 1 && (n.getX() != start.getX() || n.getZ() != start.getZ()) && rooted(l, n)) continue;   // base de otro árbol
                        out.add(n);
                        q.add(n);
                    }
        }
        return leaves >= 3 ? out : null;
    }

    private static boolean rooted(BlockGetter l, BlockPos p) {
        return l.getBlockState(p.below()).is(BlockTags.DIRT);
    }

    private static void speed(PlayerEvent.BreakSpeed e) {
        Player p = e.getEntity();
        if (p.isShiftKeyDown() || !axe(p) || e.getPosition().isEmpty()) return;
        List<BlockPos> t = tree(p.level(), e.getPosition().get(), e.getState());
        if (t == null || t.isEmpty()) return;
        // un poco más lento cuanto más grande: 10 troncos ~1.2x, 30 ~1.7x, 60+ ~2.5x
        e.setNewSpeed(e.getNewSpeed() / (1f + Math.min(60, t.size()) * 0.025f));
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !(e.getPlayer() instanceof ServerPlayer p)) return;
        BlockPos pos = e.getPos();
        BlockState st = e.getState();
        if (!st.is(BlockTags.LOGS)) return;
        boolean wasPlaced = placed(l, pos);
        if (wasPlaced) { mark(l, pos, false); return; }
        if (p.isShiftKeyDown() || p.isCreative() || !axe(p)) return;
        List<BlockPos> t = tree(l, pos, st);
        if (t == null) return;
        ItemStack tool = p.getMainHandItem();
        t.sort((a, b) -> Integer.compare(a.getY(), b.getY()));
        int i = 0;
        for (BlockPos n : t) {
            if (tool.isEmpty()) break;
            BlockState ns = l.getBlockState(n);
            Block.dropResources(ns, l, n, l.getBlockEntity(n), p, tool);
            l.removeBlock(n, false);
            if (i++ % 4 == 0) l.levelEvent(2001, n, Block.getId(ns));   // partículas y sonido (no en todos)
            tool.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            p.causeFoodExhaustion(0.005f);
        }
        List<BlockPos> logs = new ArrayList<>(t);
        logs.add(pos);
        l.getServer().tell(new net.minecraft.server.TickTask(l.getServer().getTickCount() + 1, () -> dropLeaves(l, p, logs)));   // cuando ya no está el tronco de abajo
    }

    /**
     * Hojas del árbol talado: las naturales que ya no llegan a ningún tronco (a 6 bloques, como vanilla) se caen de golpe
     * soltando lo que iban a dar (brotes, palos, manzanas). Las de árboles vecinos se quedan.
     */
    private static void dropLeaves(ServerLevel l, ServerPlayer p, List<BlockPos> logs) {
        LongOpenHashSet cand = new LongOpenHashSet();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        java.util.Map<Long, Integer> depth = new java.util.HashMap<>();
        for (BlockPos b : logs) { q.add(b); depth.put(b.asLong(), 0); }
        while (!q.isEmpty() && cand.size() < 2000) {   // hojas a menos de 7 pasos del tronco que había
            BlockPos c = q.poll();
            int d = depth.get(c.asLong());
            if (d >= 7) continue;
            for (Direction dir : Direction.values()) {
                BlockPos n = c.relative(dir);
                if (depth.containsKey(n.asLong())) continue;
                BlockState ns = l.getBlockState(n);
                if (!(ns.getBlock() instanceof LeavesBlock) || ns.getValue(LeavesBlock.PERSISTENT)) continue;
                depth.put(n.asLong(), d + 1);
                cand.add(n.asLong());
                q.add(n);
            }
        }
        if (cand.isEmpty()) return;
        // las que siguen sujetas a otro tronco (a <= 6 pasos por hojas) no se tocan
        LongOpenHashSet held = new LongOpenHashSet();
        ArrayDeque<long[]> q2 = new ArrayDeque<>();
        for (long c : cand) {
            BlockPos b = BlockPos.of(c);
            for (Direction dir : Direction.values())
                if (l.getBlockState(b.relative(dir)).is(BlockTags.LOGS)) { if (held.add(c)) q2.add(new long[]{c, 1}); break; }
        }
        while (!q2.isEmpty()) {
            long[] e = q2.poll();
            if (e[1] >= 6) continue;
            BlockPos b = BlockPos.of(e[0]);
            for (Direction dir : Direction.values()) {
                long n = b.relative(dir).asLong();
                if (cand.contains(n) && held.add(n)) q2.add(new long[]{n, e[1] + 1});
            }
        }
        int i = 0;
        for (long c : cand) {
            if (held.contains(c)) continue;
            BlockPos b = BlockPos.of(c);
            BlockState st = l.getBlockState(b);
            if (!(st.getBlock() instanceof LeavesBlock)) continue;
            Block.dropResources(st, l, b, null);   // su botín normal (sin tijeras): brotes, palos, manzanas
            l.removeBlock(b, false);
            if (i++ % 6 == 0) l.levelEvent(2001, b, Block.getId(st));
        }
    }
}
