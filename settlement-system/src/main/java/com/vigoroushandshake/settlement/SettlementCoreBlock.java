package com.vigoroushandshake.settlement;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;

public final class SettlementCoreBlock extends BaseEntityBlock {
    public static final MapCodec<SettlementCoreBlock> CODEC = simpleCodec(SettlementCoreBlock::new);

    public SettlementCoreBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SettlementCoreBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity instanceof SettlementCoreBlockEntity core ? core : null;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SettlementCoreBlockEntity core) {
            Containers.dropContents(level, pos, core);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof SettlementCoreBlockEntity core) || !core.canOpen(player)) {
            return InteractionResult.FAIL;
        }
        SettlementData.Settlement settlement = SettlementData.get(level.getServer())
            .findAt(level.dimension().location(), pos);
        if (settlement == null || !settlement.center.equals(pos) || !settlement.isMember(player.getUUID())) {
            return InteractionResult.FAIL;
        }
        SettlementNetworking.sendTownCenter(serverPlayer, settlement);
        serverPlayer.openMenu(core);
        return InteractionResult.CONSUME;
    }
}
