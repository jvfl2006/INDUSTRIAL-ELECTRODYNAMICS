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

public final class GridBlock extends IedHorizontalElectricBlock implements IBE<IedDeviceBlockEntity>{
 public static final BooleanProperty CLOSED=EquipmentMotionProperties.CLOSED;
 public static final IntegerProperty MOTION=EquipmentMotionProperties.MOTION;
 final GridKind kind;
 public GridBlock(Properties p,GridKind k){super(p);kind=k;registerDefaultState(defaultBlockState().setValue(CLOSED,k==GridKind.FUSE).setValue(MOTION,0).setValue(LargeEquipmentAssembly.LARGE,false));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(CLOSED,MOTION,LargeEquipmentAssembly.LARGE);}
 void initializeTerminals(){GridGeometry.initialize(this,kind);}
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
 @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
 @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.GRID_ENTITY.get();}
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
