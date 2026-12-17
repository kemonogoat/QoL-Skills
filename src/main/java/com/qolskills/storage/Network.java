package com.qolskills.storage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/**
 * Recorre los conectores desde una terminal o estación y junta los inventarios.
 * <ul>
 *   <li>Conector omnidireccional: une sus 6 caras (inventorios, otros conectores, terminal/estación).</li>
 *   <li>Conector direccional: lee el inventario de su cara trasera y entrega por la delantera (la flecha). Las caras de los
 *       lados no tocan nada, salvo que otro conector direccional apunte hacia él (giro en L).</li>
 * </ul>
 */
public final class Network {
    /** Tope de conectores recorridos por red (que una red enorme no congele el servidor). */
    private static final int MAX_NODES = 2048;
    /** Solo se mete en inventarios "de guardar" (cofres, barriles, shulkers...), no en hornos ni yunques. */
    private static final int MIN_INSERT_SLOTS = 9;

    public record Source(BlockPos pos, @Nullable Entity entity, IItemHandler handler, BlockState state) {
        public Component name() {
            return entity != null ? entity.getDisplayName() : state.getBlock().getName();
        }

        public ItemStack icon() {
            if (entity != null) {
                ItemStack st = entity.getPickResult();
                return st == null ? ItemStack.EMPTY : st;
            }
            return new ItemStack(state.getBlock());
        }
    }

    private Network() {}

    private static boolean ours(BlockState s) {
        return s.getBlock() instanceof LinkBlock || s.getBlock() instanceof HubBlock || s.getBlock() instanceof TerminalBlock
                || s.getBlock() instanceof StationBlock;
    }

    /** ¿El bloque en n (que está en la dirección d desde el que pregunta) le manda señal? */
    private static boolean feeds(Level lv, BlockPos n, Direction d) {
        if (!lv.isLoaded(n)) return false;
        BlockState s = lv.getBlockState(n);
        if (s.getBlock() instanceof HubBlock) return true;
        return s.getBlock() instanceof LinkBlock && s.getValue(LinkBlock.FACING) == d.getOpposite();
    }

    /** Inventarios conectados a una terminal o estación en start (incluye los que estén pegados a ella). */
    public static List<Source> discover(Level lv, BlockPos start, Set<Object> seen) {
        List<Source> out = new ArrayList<>();
        Set<BlockPos> nodes = new HashSet<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        nodes.add(start);
        for (Direction d : Direction.values()) {
            BlockPos n = start.relative(d);
            if (feeds(lv, n, d)) { if (nodes.add(n)) q.add(n); }
            else inventory(lv, n, d.getOpposite(), out, seen);
        }
        while (!q.isEmpty() && nodes.size() < MAX_NODES) {
            BlockPos p = q.poll();
            BlockState s = lv.getBlockState(p);
            if (s.getBlock() instanceof HubBlock) {
                for (Direction d : Direction.values()) {
                    BlockPos n = p.relative(d);
                    if (feeds(lv, n, d)) { if (nodes.add(n)) q.add(n); }
                    else inventory(lv, n, d.getOpposite(), out, seen);
                }
            } else if (s.getBlock() instanceof LinkBlock) {
                Direction f = s.getValue(LinkBlock.FACING), back = f.getOpposite();
                for (Direction d : Direction.values()) {
                    if (d == f) continue;   // por delante solo entrega
                    BlockPos n = p.relative(d);
                    if (!lv.isLoaded(n)) continue;
                    BlockState ns = lv.getBlockState(n);
                    boolean hub = ns.getBlock() instanceof HubBlock;
                    if (hub ? d == back : feeds(lv, n, d)) { if (nodes.add(n)) q.add(n); }
                    else if (d == back) inventory(lv, n, f, out, seen);
                }
            }
        }
        return out;
    }

    private static void inventory(Level lv, BlockPos n, Direction side, List<Source> out, Set<Object> seen) {
        if (!lv.isLoaded(n)) return;
        BlockState s = lv.getBlockState(n);
        if (ours(s)) return;
        BlockPos key = n.immutable();
        if (!s.isAir()) {
            if (seen.contains(key)) return;
            IItemHandler h = lv.getCapability(Capabilities.ItemHandler.BLOCK, n, side);
            if (h != null) {
                seen.add(key);
                // cofre doble: las dos mitades dan el mismo inventario
                if (s.getBlock() instanceof ChestBlock && s.getValue(ChestBlock.TYPE) != ChestType.SINGLE)
                    seen.add(n.relative(ChestBlock.getConnectedDirection(s)).immutable());
                out.add(new Source(key, null, h, s));
                return;
            }
        }
        // vagonetas con cofre / tolva, botes con cofre...
        for (Entity e : lv.getEntities((Entity) null, new AABB(n), e -> e instanceof ContainerEntity && e.isAlive())) {
            if (!seen.add(e.getUUID())) continue;
            IItemHandler h = e.getCapability(Capabilities.ItemHandler.ENTITY_AUTOMATION, side);
            if (h == null) h = e.getCapability(Capabilities.ItemHandler.ENTITY, null);
            if (h != null) out.add(new Source(key, e, h, s));
        }
    }

    /** Todo lo que ve una terminal: su red y la de las estaciones encendidas de su canal a 10 chunks o menos. */
    public static List<Source> forTerminal(ServerLevel lv, BlockPos pos, int channel, int[] stationsOut) {
        Set<Object> seen = new HashSet<>();
        List<Source> all = new ArrayList<>(discover(lv, pos, seen));
        int n = 0;
        for (StationBlockEntity st : StationBlockEntity.inRange(lv, pos, channel)) {
            all.addAll(discover(lv, st.getBlockPos(), seen));
            n++;
        }
        if (stationsOut != null) stationsOut[0] = n;
        return all;
    }

    public static boolean inRange(BlockPos a, BlockPos b) {
        ChunkPos ca = new ChunkPos(a), cb = new ChunkPos(b);
        return Math.abs(ca.x - cb.x) <= Storage.RANGE_CHUNKS && Math.abs(ca.z - cb.z) <= Storage.RANGE_CHUNKS;
    }

    // ------------------------------------------------------------ contenido

    /** Clave para agrupar: mismo objeto y mismos componentes. */
    public record Key(ItemStack st) {
        @Override public boolean equals(Object o) { return o instanceof Key k && ItemStack.isSameItemSameComponents(st, k.st); }

        @Override public int hashCode() { return ItemStack.hashItemAndComponents(st); }
    }

    public static Map<Key, long[]> totals(List<Source> sources) {
        Map<Key, long[]> m = new LinkedHashMap<>();
        for (Source s : sources) {
            IItemHandler h = s.handler;
            for (int i = 0, n = h.getSlots(); i < n; i++) {
                ItemStack st = h.getStackInSlot(i);
                if (st.isEmpty()) continue;
                long[] c = m.get(new Key(st));
                if (c == null) m.put(new Key(st.copyWithCount(1)), new long[]{st.getCount()});
                else c[0] += st.getCount();
            }
        }
        return m;
    }

    /** Saca hasta want unidades de proto de la red. */
    public static ItemStack extract(List<Source> sources, ItemStack proto, int want) {
        ItemStack got = ItemStack.EMPTY;
        for (Source s : sources) {
            IItemHandler h = s.handler;
            for (int i = 0, n = h.getSlots(); i < n && want > 0; i++) {
                if (!ItemStack.isSameItemSameComponents(h.getStackInSlot(i), proto)) continue;
                ItemStack ex = h.extractItem(i, want, false);
                if (ex.isEmpty()) continue;
                if (got.isEmpty()) got = ex;
                else got.grow(ex.getCount());
                want -= ex.getCount();
            }
            if (want <= 0) break;
        }
        return got;
    }

    /** Mete el stack en la red; devuelve lo que no cupo. Primero donde ya hay de lo mismo, luego en huecos vacíos. */
    public static ItemStack insert(List<Source> sources, ItemStack st) {
        if (st.isEmpty()) return st;
        ItemStack rest = st;
        for (Source s : sources) {   // primero junto a los que ya tienen ese objeto
            if (s.handler.getSlots() < MIN_INSERT_SLOTS || !contains(s.handler, rest)) continue;
            rest = ItemHandlerHelper.insertItemStacked(s.handler, rest, false);
            if (rest.isEmpty()) return rest;
        }
        for (Source s : sources) {
            if (s.handler.getSlots() < MIN_INSERT_SLOTS) continue;
            rest = ItemHandlerHelper.insertItemStacked(s.handler, rest, false);
            if (rest.isEmpty()) return rest;
        }
        return rest;
    }

    private static boolean contains(IItemHandler h, ItemStack st) {
        for (int i = 0, n = h.getSlots(); i < n; i++) if (ItemStack.isSameItemSameComponents(h.getStackInSlot(i), st)) return true;
        return false;
    }
}
