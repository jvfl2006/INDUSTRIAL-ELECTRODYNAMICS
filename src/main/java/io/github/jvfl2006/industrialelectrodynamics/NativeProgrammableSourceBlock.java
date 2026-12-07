package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Same registry identity and geometry, but no legacy electrical interface. */
final class NativeProgrammableSourceBlock extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity> {
    NativeProgrammableSourceBlock(Properties properties){super(properties);}
    @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
    @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.SOURCE_ENTITY.get();}
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!level.isClientSide&&player instanceof net.minecraft.server.level.ServerPlayer server)LabNetwork.open(server,pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
