package com.qolskills.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class TerminalBlockEntity extends BlockEntity {
    private int channel;

    public TerminalBlockEntity(BlockPos pos, BlockState s) { super(Storage.TERMINAL_BE.get(), pos, s); }

    public int channel() { return channel; }

    public void setChannel(int c) {
        channel = c;
        setChanged();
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
