package com.qolskills.storage;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Menú de la estación (sin slots): canal, encendida y vista previa de los inventarios conectados. */
public class StationMenu extends AbstractContainerMenu {
    public final BlockPos pos;
    private final Player player;
    private int tick = 19;

    // lado cliente
    public Storage.StationInfo info;

    public StationMenu(int id, Inventory inv, BlockPos pos) {
        super(Storage.STATION_MENU.get(), id);
        this.pos = pos;
        this.player = inv.player;
    }

    private StationBlockEntity be() {
        return player.level().getBlockEntity(pos) instanceof StationBlockEntity s ? s : null;
    }

    @Override
    public boolean stillValid(Player p) {
        return be() != null && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }

    @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (player instanceof ServerPlayer sp && ++tick >= 20) {
            tick = 0;
            send(sp);
        }
    }

    public void set(int ch, boolean on) {
        StationBlockEntity st = be();
        if (st == null) return;
        st.set(ch, on);
        if (player instanceof ServerPlayer sp) send(sp);
    }

    private void send(ServerPlayer sp) {
        StationBlockEntity st = be();
        if (st == null) return;
        List<Storage.SourceInfo> out = new ArrayList<>();
        for (Network.Source s : Network.discover(sp.level(), pos, new java.util.HashSet<>())) {
            int used = 0, total = s.handler().getSlots();
            long items = 0;
            for (int i = 0; i < total; i++) {
                ItemStack it = s.handler().getStackInSlot(i);
                if (!it.isEmpty()) { used++; items += it.getCount(); }
            }
            out.add(new Storage.SourceInfo(s.icon(), s.name(), s.pos(), used, total, items));
            if (out.size() >= 256) break;
        }
        PacketDistributor.sendToPlayer(sp, new Storage.StationInfo(containerId, st.on(), st.channel(), -1, out));
    }
}
