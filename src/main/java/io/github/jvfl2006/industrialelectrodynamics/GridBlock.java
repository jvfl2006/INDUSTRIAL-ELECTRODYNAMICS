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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

public final class GridBlock extends IedHorizontalElectricBlock implements IBE<GridEntity>{
 public static final BooleanProperty CLOSED=BooleanProperty.create("closed");
 public static final IntegerProperty MOTION=IntegerProperty.create("motion",0,io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile.STEPS);
 final GridKind kind;
 public GridBlock(Properties p,GridKind k){super(p);kind=k;registerDefaultState(defaultBlockState().setValue(CLOSED,k==GridKind.FUSE).setValue(MOTION,0).setValue(LargeEquipmentAssembly.LARGE,false));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(CLOSED,MOTION,LargeEquipmentAssembly.LARGE);}
 void initializeTerminals(){
   IedTerminalBox[] t;
   if(kind.compactConnector()){
     t=kind.junction()?new IedTerminalBox[]{
       terminal("WEST",0,6,6,4,10,10,0xd4ba77),terminal("EAST",12,6,6,16,10,10,0xd4ba77),
       terminal("NORTH",6,6,0,10,10,4,0xd4ba77),terminal("SOUTH",6,6,12,10,10,16,0xd4ba77)}:
       new IedTerminalBox[]{terminal("A",1,6,6,5,10,10,0xd4ba77),terminal("B",11,6,6,15,10,10,0xd4ba77)};
     var compact=Shapes.or(box(0,0,0,16,2,16),box(4,2,4,12,6,12),box(0,6,6,16,8,10));
     if(kind.junction())compact=Shapes.or(compact,box(6,6,0,10,8,16),box(0,6,6,4,10,10),box(12,6,6,16,10,10),box(6,6,0,10,10,4),box(6,6,12,10,10,16));
     else compact=Shapes.or(compact,box(1,6,6,5,10,10),box(11,6,6,15,10,10));
     setTerminalCollection(horizontalNorthTerminals(this,t,compact));
     return;
   }
   if(kind.terminals==1)t=new IedTerminalBox[]{terminal("EARTH",6,12,6,10,16,10,0x94b486)};
   else if(kind.junction())t=new IedTerminalBox[]{terminal("WEST",0,11,6,4,15,10,0xd4ba77),terminal("EAST",12,11,6,16,15,10,0xd4ba77),terminal("NORTH",6,11,0,10,15,4,0xd4ba77),terminal("SOUTH",6,11,12,10,15,16,0xd4ba77)};
   else if(kind.terminals==4)t=new IedTerminalBox[]{terminal("P1",2,12,2,6,16,6,0xb97a42),terminal("P2",10,12,2,14,16,6,0xb97a42),terminal("S1",2,12,10,6,16,14,0xd9bd73),terminal("S2",10,12,10,14,16,14,0xd9bd73)};
   else t=new IedTerminalBox[]{terminal("A / LINE",1,12,6,5,16,10,0xd4ba77),terminal("B / LOAD",11,12,6,15,16,10,0xd4ba77)};
   var shape=box(0,0,0,16,12,16);
   if(kind.terminals==1)shape=Shapes.or(shape,box(6,12,6,10,16,10));
   else if(kind.junction())shape=Shapes.or(shape,box(0,11,6,4,15,10),box(12,11,6,16,15,10),box(6,11,0,10,15,4),box(6,11,12,10,15,16));
   else if(kind.terminals==4)shape=Shapes.or(shape,box(2,12,2,6,16,6),box(10,12,2,14,16,6),box(2,12,10,6,16,14),box(10,12,10,14,16,14));
   else shape=Shapes.or(shape,box(1,12,6,5,16,10),box(11,12,6,15,16,10));
   setTerminalCollection(horizontalNorthTerminals(this,t,shape));
 }
 private static IedTerminalBox terminal(String name,int x,int y,int z,int X,int Y,int Z,int color){return new IedTerminalBox(Component.literal(name),x,y,z,X,Y,Z).withColor(color);}
 int terminalTowards(BlockState s,Direction dir){
   Direction front=s.getValue(HORIZONTAL_FACING),right=front.getClockWise();
   if(dir==right)return 1;if(dir==right.getOpposite())return 0;
   if(kind.junction()){if(dir==front)return 2;if(dir==front.getOpposite())return 3;}return -1;
 }
 @Override public BlockPos nativeTerminalCell(BlockPos master,BlockState s,int i){
  var layout=LargeEquipmentAssembly.layout(s);if(layout==null)return master;
  int cell=layout.portCell(i);if(cell<0)throw new IllegalArgumentException("terminal outside equipment footprint");
  return layout.cell(master,s.getValue(HORIZONTAL_FACING),cell);
 }
 @Override public IedTerminalBox nativeTerminal(BlockState s,int i){var k=LargeEquipmentAssembly.layout(s);return k==null?super.nativeTerminal(s,i):k.terminal(i,s.getValue(HORIZONTAL_FACING));}
 @Override public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){var k=LargeEquipmentAssembly.layout(s);return k==null?super.getShape(s,l,p,c):k.shape(0,s.getValue(HORIZONTAL_FACING));}
 @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c){return LargeEquipmentAssembly.placement(c,super.getStateForPlacement(c),LargeEquipmentLayout.of(kind));}
 @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,net.minecraft.world.entity.LivingEntity e,net.minecraft.world.item.ItemStack stack){super.setPlacedBy(l,p,s,e,stack);LargeEquipmentAssembly.place(l,p,s);}
 @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){LargeEquipmentAssembly.remove(l,p,s,next);super.onRemove(s,l,p,next,moving);}
 @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return s.getValue(LargeEquipmentAssembly.LARGE)?net.minecraft.world.level.material.PushReaction.BLOCK:super.getPistonPushReaction(s);}
 @Override public InteractionResult onWrenched(BlockState s,net.minecraft.world.item.context.UseOnContext c){return s.getValue(LargeEquipmentAssembly.LARGE)?InteractionResult.FAIL:super.onWrenched(s,c);}
 @Override public boolean accepts(net.minecraft.world.item.ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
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
