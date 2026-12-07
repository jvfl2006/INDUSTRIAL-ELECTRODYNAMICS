package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

public final class NativeTransformerBlock extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity> {
    final boolean modular;
    public NativeTransformerBlock(Properties p,boolean modular){super(p);this.modular=modular;}
    public void initializeTerminals(){TransformerGeometry.initialize(this);}
    @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
    @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.TRANSFORMER_ENTITY.get();}
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!level.isClientSide&&player instanceof ServerPlayer sp)LabNetwork.open(sp,pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
