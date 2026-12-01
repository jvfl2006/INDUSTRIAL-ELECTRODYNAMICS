package io.github.jvfl2006.industrialelectrodynamics;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public final class GridBlock extends HorizontalElectricBlock implements IBE<GridEntity>{
 public static final BooleanProperty CLOSED=BooleanProperty.create("closed");
 final GridKind kind;
 public GridBlock(Properties p,GridKind k){super(p);kind=k;registerDefaultState(defaultBlockState().setValue(CLOSED,false));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(CLOSED);}
 void initializeTerminals(){
   TerminalBoundingBox[] t;
   if(kind.terminals==1)t=new TerminalBoundingBox[]{terminal("EARTH",6,12,6,10,16,10,0x94b486)};
   else if(kind.terminals==4)t=new TerminalBoundingBox[]{terminal("P1",2,12,2,6,16,6,0xb97a42),terminal("P2",10,12,2,14,16,6,0xb97a42),terminal("S1",2,12,10,6,16,14,0xd9bd73),terminal("S2",10,12,10,14,16,14,0xd9bd73)};
   else t=new TerminalBoundingBox[]{terminal("A / LINE",1,12,6,5,16,10,0xd4ba77),terminal("B / LOAD",11,12,6,15,16,10,0xd4ba77)};
   var shape=box(0,0,0,16,12,16);
   if(kind.terminals==1)shape=Shapes.or(shape,box(6,12,6,10,16,10));
   else if(kind.terminals==4)shape=Shapes.or(shape,box(2,12,2,6,16,6),box(10,12,2,14,16,6),box(2,12,10,6,16,14),box(10,12,10,14,16,14));
   else shape=Shapes.or(shape,box(1,12,6,5,16,10),box(11,12,6,15,16,10));
   setTerminalCollection(horizontalNorthTerminals(this,t,shape));
 }
 private static TerminalBoundingBox terminal(String name,int x,int y,int z,int X,int Y,int Z,int color){return new TerminalBoundingBox(Component.literal(name),x,y,z,X,Y,Z).withColor(color);}
 @Override public Class<GridEntity> getBlockEntityClass(){return GridEntity.class;}
 @Override public BlockEntityType<? extends GridEntity> getBlockEntityType(){return LabRegistry.GRID_ENTITY.get();}
 @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
   boolean stick=p.getItemInHand(hand).is(LabRegistry.HOT_STICK.get());
   if(!p.getItemInHand(hand).isEmpty()&&!stick)return InteractionResult.PASS;
   if(!level.isClientSide&&p instanceof ServerPlayer sp){
      if(stick&&kind.switching&&sp.mayBuild()&&level.getBlockEntity(pos) instanceof GridEntity e){e.toggle();sp.displayClientMessage(Component.translatable("ied.grid.commanded"),true);}
      else LabNetwork.open(sp,pos);
   }
   return InteractionResult.sidedSuccess(level.isClientSide);
 }
}
