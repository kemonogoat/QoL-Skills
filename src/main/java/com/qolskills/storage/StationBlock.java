package com.qolskills.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Estación de señal: transmite por su canal los inventarios conectados (a terminales a 10 chunks o menos). */
public class StationBlock extends Block implements EntityBlock {
    public static final BooleanProperty ON = BlockStateProperties.POWERED;

    public StationBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(ON, true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(ON); }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new StationBlockEntity(pos, s); }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level lv, BlockPos pos, Player p, BlockHitResult hit) {
        if (!lv.isClientSide && p instanceof ServerPlayer sp)
            sp.openMenu(new SimpleMenuProvider((id, inv, pl) -> new StationMenu(id, inv, pos), Component.translatable("block.qolskills.signal_station")),
                    buf -> buf.writeBlockPos(pos));
        return InteractionResult.sidedSuccess(lv.isClientSide);
    }
}
