package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
/** Native two-terminal consumer. Shape and terminal locations share model coordinates. */
final class NativeUrbanLampBlock extends NativeLabDeviceBlock {
 static final IntegerProperty LIGHT=IntegerProperty.create("light",0,15);
 NativeUrbanLampBlock(Properties p,LabKind kind){super(p,kind);registerDefaultState(defaultBlockState().setValue(LIGHT,0));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(LIGHT);}
 static int light(BlockState s){return s.getValue(LIGHT);}
 @Override public void onRemove(BlockState old,net.minecraft.world.level.Level w,net.minecraft.core.BlockPos p,BlockState next,boolean moving){
  if(!old.is(next.getBlock())&&w instanceof net.minecraft.server.level.ServerLevel server)
   UrbanLightProjection.update(server,p,kind,old.getValue(IedHorizontalDeviceBlock.HORIZONTAL_FACING),0);
  super.onRemove(old,w,p,next,moving);
 }
 void initialize(){
  var a=new IedTerminalBox(Component.translatable("ied.urban.line"),10,12,6,14,16,10).withColor(0xffb87343);
  var n=new IedTerminalBox(Component.translatable("ied.urban.return"),2,12,6,6,16,10).withColor(0x5577ff);
  VoxelShape shape=Shapes.or(Block.box(10,12,6,14,16,10),Block.box(2,12,6,6,16,10));
  double[][] parts=switch(kind){
  case URBAN_STREET_LED -> new double[][]{{2,3,1,14,8,13},{6,3,12,10,6,16},{5,8,4,11,9,9}};
  case URBAN_STREET_SODIUM -> new double[][]{{3,2,1,13,9,13},{6,4,12,10,7,16},{5,1,3,11,2,11}};
  case URBAN_FLOODLIGHT -> new double[][]{{1,5,2,15,14,14},{3,0,6,13,5,12}};
  case URBAN_HIGH_BAY -> new double[][]{{1,2,1,15,8,15},{5,8,5,11,12,11}};
  case URBAN_CEILING_LED -> new double[][]{{1,6,1,15,10,15},{5,10,5,11,12,11}};
  case URBAN_TUBE_LIGHT -> new double[][]{{1,5,3,15,11,13},{4,11,6,12,12,10}};
  default -> throw new IllegalStateException("Not a luminaire");};
  for(double[] b:parts)shape=Shapes.or(shape,Block.box(b[0],b[1],b[2],b[3],b[4],b[5]));
  if(kind==LabKind.URBAN_STREET_LED||kind==LabKind.URBAN_STREET_SODIUM)shape=Shapes.or(shape,Block.box(3,9,6,13,12,10));
  setTerminalCollection(horizontalNorthTerminals(this,new IedTerminalBox[]{a,n},shape));
 }
}
