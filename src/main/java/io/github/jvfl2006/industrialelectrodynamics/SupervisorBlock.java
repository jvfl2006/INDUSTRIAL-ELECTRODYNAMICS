package io.github.jvfl2006.industrialelectrodynamics;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

/** The control panel exposes no physical power terminals. */
public final class SupervisorBlock extends HorizontalElectricBlock implements IBE<SupervisorEntity>{
 public SupervisorBlock(Properties p){super(p);}
 void initializeTerminals(){setTerminalCollection(horizontalNorthTerminals(this,new TerminalBoundingBox[0],box(2,0,2,14,12,14)));}
 @Override public Class<SupervisorEntity> getBlockEntityClass(){return SupervisorEntity.class;}
 @Override public BlockEntityType<? extends SupervisorEntity> getBlockEntityType(){return LabRegistry.SUPERVISOR_ENTITY.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
   if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;
   if(!l.isClientSide&&player instanceof ServerPlayer sp)LabNetwork.open(sp,p);
   return InteractionResult.sidedSuccess(l.isClientSide);
 }
}
