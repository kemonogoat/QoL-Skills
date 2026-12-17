package com.qolskills.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Menú de la terminal: solo tu inventario como slots; la lista de la red va por paquetes (y solo mientras está abierta). */
public class TerminalMenu extends AbstractContainerMenu {
    /** Entradas como mucho en la lista (para no pasar del tamaño de paquete). */
    private static final int MAX_ENTRIES = 6000;

    public final BlockPos pos;
    private final Player player;
    private int tick = 9, lastHash, cacheAge;
    private List<Network.Source> cache;

    // lado cliente
    public List<ItemStack> items = List.of();
    public List<Long> counts = List.of();
    public int sources, stations, channel;
    public long version;

    public TerminalMenu(int id, Inventory inv, BlockPos pos) {
        super(Storage.TERMINAL_MENU.get(), id);
        this.pos = pos;
        this.player = inv.player;
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 0));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 0));
    }

    private TerminalBlockEntity be() {
        return player.level().getBlockEntity(pos) instanceof TerminalBlockEntity t ? t : null;
    }

    @Override
    public boolean stillValid(Player p) {
        return be() != null && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }

    private int[] stationCount = new int[1];

    private List<Network.Source> sources(boolean fresh) {
        TerminalBlockEntity t = be();
        if (t == null || !(player.level() instanceof ServerLevel lv)) return List.of();
        if (fresh || cache == null || cacheAge >= 40) {
            cache = Network.forTerminal(lv, pos, t.channel(), stationCount);
            cacheAge = 0;
        }
        return cache;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!(player instanceof ServerPlayer sp)) return;
        cacheAge++;
        if (++tick >= 10) {
            tick = 0;
            sync(sp, false);
        }
    }

    private void sync(ServerPlayer sp, boolean force) {
        TerminalBlockEntity t = be();
        if (t == null) return;
        List<Network.Source> src = sources(false);
        Map<Network.Key, long[]> tot = Network.totals(src);
        List<ItemStack> it = new ArrayList<>(Math.min(tot.size(), MAX_ENTRIES));
        List<Long> ct = new ArrayList<>(it.size());
        int h = 17 * 31 + src.size() * 7 + stationCount[0] * 13 + t.channel();
        for (var e : tot.entrySet()) {
            if (it.size() >= MAX_ENTRIES) break;
            it.add(e.getKey().st());
            ct.add(e.getValue()[0]);
            h = h * 31 + e.getKey().hashCode();
            h = h * 31 + Long.hashCode(e.getValue()[0]);
        }
        if (!force && h == lastHash) return;
        lastHash = h;
        PacketDistributor.sendToPlayer(sp, new Storage.TermList(containerId, it, ct, src.size(), stationCount[0], t.channel()));
    }

    /** Clic en la lista (ver Storage.TermAction). */
    public void action(ServerPlayer sp, ItemStack proto, int mode) {
        List<Network.Source> src = sources(true);
        ItemStack carried = getCarried();
        switch (mode) {
            case 0, 1 -> {
                if (!carried.isEmpty() || proto.isEmpty()) return;
                int max = proto.getMaxStackSize(), want = max;
                if (mode == 1) {
                    long have = 0;
                    var tot = Network.totals(src).get(new Network.Key(proto));
                    if (tot != null) have = tot[0];
                    want = (int) Math.max(1, (Math.min(max, have) + 1) / 2);
                }
                setCarried(Network.extract(src, proto, want));
            }
            case 2 -> {
                if (proto.isEmpty()) return;
                ItemStack got = Network.extract(src, proto, proto.getMaxStackSize());
                if (got.isEmpty()) return;
                sp.getInventory().add(got);
                if (!got.isEmpty()) {   // no cabía todo: lo que sobra vuelve a la red (o al suelo si ya no cabe)
                    ItemStack rest = Network.insert(src, got);
                    if (!rest.isEmpty()) sp.drop(rest, false);
                }
            }
            case 3 -> { if (!carried.isEmpty()) setCarried(Network.insert(src, carried)); }
            case 4 -> {
                if (carried.isEmpty()) return;
                if (Network.insert(src, carried.copyWithCount(1)).isEmpty()) carried.shrink(1);
            }
            default -> { return; }
        }
        broadcastChanges();
        sync(sp, true);
    }

    public void setChannel(int ch) {
        TerminalBlockEntity t = be();
        if (t == null) return;
        t.setChannel(ch);
        cache = null;
        if (player instanceof ServerPlayer sp) sync(sp, true);
    }

    /** Shift-clic en tu inventario: a la red. */
    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        if (p.level().isClientSide || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot s = slots.get(index);
        if (!s.hasItem()) return ItemStack.EMPTY;
        ItemStack rest = Network.insert(sources(true), s.getItem().copy());
        s.set(rest);
        s.setChanged();
        if (p instanceof ServerPlayer sp) sync(sp, true);
        return ItemStack.EMPTY;
    }
}
