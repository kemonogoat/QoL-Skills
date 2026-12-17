package com.qolskills.storage;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Terminal: abre la lista de todo lo que hay en la red. */
public class TerminalBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<TerminalBlock> CODEC = simpleCodec(TerminalBlock::new);

    public TerminalBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new TerminalBlockEntity(pos, s); }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level lv, BlockPos pos, Player p, BlockHitResult hit) {
        if (!lv.isClientSide && p instanceof ServerPlayer sp)
            sp.openMenu(new SimpleMenuProvider((id, inv, pl) -> new TerminalMenu(id, inv, pos), Component.translatable("block.qolskills.storage_terminal")),
                    buf -> buf.writeBlockPos(pos));
        return InteractionResult.sidedSuccess(lv.isClientSide);
    }
}
