package io.github.jvfl2006.industrialelectrodynamics;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
public final class PhaseBlock extends HorizontalElectricBlock implements IBE<PhaseEntity>{
 final PhaseKind kind;
 public PhaseBlock(Properties p,PhaseKind kind){super(p);this.kind=kind;registerDefaultState(defaultBlockState().setValue(GridBlock.MOTION,0));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(GridBlock.MOTION);}
 void initializeTerminals(){
   var shape=box(0,0,0,16,12,16);
   TerminalBoundingBox[] t=new TerminalBoundingBox[kind.count];int[] color={0xbd6650,0xd7b958,0x6f96c3,0x999a8c};String[] phases={"A","B","C","N"};
   for(int j=0;j<t.length;j++){int x=2+4*(j%4),z=j<4?3:13;
     if(kind.board()){boolean delta=kind==PhaseKind.DELTA;String[] names=delta?new String[]{"A / U1","B / V1","C / W1","U2","V2","W2"}:new String[]{"A / U1","B / V1","C / W1","N","U2","V2","W2"};if(delta){x=2+4*(j%3);z=j<3?3:13;}t[j]=new TerminalBoundingBox(Component.literal(names[j]),x-1.5,12,z-1.5,x+1.5,16,z+1.5).withColor(color[delta?j%3:j%4]);shape=net.minecraft.world.phys.shapes.Shapes.or(shape,box(x-1.5,12,z-1.5,x+1.5,16,z+1.5));continue;}
     t[j]=new TerminalBoundingBox(Component.literal((kind==PhaseKind.SOURCE?"":j<4?"IN ":"OUT ")+phases[j%4]),x-1.5,12,z-1.5,x+1.5,16,z+1.5).withColor(color[j%4]);}
   setTerminalCollection(horizontalNorthTerminals(this,t,shape));
 }
 @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
 @Override public Class<PhaseEntity> getBlockEntityClass(){return PhaseEntity.class;}
 @Override public BlockEntityType<? extends PhaseEntity> getBlockEntityType(){return LabRegistry.PHASE_ENTITY.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
   if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
   if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);return InteractionResult.sidedSuccess(l.isClientSide);
 }
}
