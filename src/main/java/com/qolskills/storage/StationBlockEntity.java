package com.qolskills.storage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Estación: canal y encendida/apagada. Las cargadas se apuntan en una lista por mundo para que las terminales las encuentren rápido. */
public class StationBlockEntity extends BlockEntity {
    private static final Map<Level, Set<StationBlockEntity>> LOADED = new WeakHashMap<>();

    private int channel;

    public StationBlockEntity(BlockPos pos, BlockState s) { super(Storage.STATION_BE.get(), pos, s); }

    public int channel() { return channel; }

    public boolean on() { return getBlockState().getValue(StationBlock.ON); }

    public void set(int ch, boolean on) {
        channel = ch;
        setChanged();
        if (level != null && on() != on) level.setBlock(worldPosition, getBlockState().setValue(StationBlock.ON, on), 3);
    }

    /** Estaciones encendidas del canal, cargadas y a 10 chunks o menos. */
    public static List<StationBlockEntity> inRange(Level lv, BlockPos pos, int channel) {
        Set<StationBlockEntity> set = LOADED.get(lv);
        if (set == null || set.isEmpty()) return Collections.emptyList();
        List<StationBlockEntity> out = new ArrayList<>();
        for (StationBlockEntity st : set)
            if (!st.isRemoved() && st.channel == channel && st.on() && Network.inRange(pos, st.worldPosition)) out.add(st);
        return out;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) LOADED.computeIfAbsent(level, k -> Collections.newSetFromMap(new java.util.IdentityHashMap<>())).add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        forget();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        forget();
    }

    private void forget() {
        if (level == null) return;
        Set<StationBlockEntity> set = LOADED.get(level);
        if (set != null) set.remove(this);
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider reg) {
        super.saveAdditional(t, reg);
        t.putInt("channel", channel);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider reg) {
        super.loadAdditional(t, reg);
        channel = t.getInt("channel");
    }
}
