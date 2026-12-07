package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The control panel exposes no physical power terminals. */
public final class NativeSupervisorBlock extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
 public NativeSupervisorBlock(Properties p){super(p);}
 void initializeTerminals(){WindingViewFactory.supervisorGeometry(this);}
 @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
 @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.SUPERVISOR_ENTITY.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
   if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;
   if(!l.isClientSide&&player instanceof ServerPlayer sp)LabNetwork.open(sp,p);
   return InteractionResult.sidedSuccess(l.isClientSide);
 }
}
