package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.Shapes;
final class CoilGeometry{
 private CoilGeometry(){}
 public static final DirectionProperty AXIS_DIRECTION=BlockStateProperties.FACING;
 public static final IntegerProperty PORT_ROTATION=IntegerProperty.create("port_rotation",0,3);
 public static final BooleanProperty START=BooleanProperty.create("winding_start"), END=BooleanProperty.create("winding_end");
 static final int[] DOT={14,1,4,16,7,12}, RETURN={14,9,4,16,15,12}, BODY={1,0,1,15,16,15};
 static void initialize(IedDeviceBlock block){
   block.setTerminalCollection(IedTerminalCollection.builder(block)
     .forAllStates(s->{Direction axis=s.getValue(AXIS_DIRECTION);int spin=s.getValue(PORT_ROTATION);
       return new IedTerminalBox[]{
         s.getValue(START)?PortGeometry.terminal("DOT / winding start",0xe4b56d,DOT,axis,spin):null,
         s.getValue(END)?PortGeometry.terminal("RETURN / winding end",0xc47948,RETURN,axis,spin):null};})
     .withShapeMapper(s->{Direction axis=s.getValue(AXIS_DIRECTION);int spin=s.getValue(PORT_ROTATION);
       var shape=PortGeometry.shape(BODY,axis,spin);if(s.getValue(START))shape=Shapes.or(shape,PortGeometry.shape(DOT,axis,spin));if(s.getValue(END))shape=Shapes.or(shape,PortGeometry.shape(RETURN,axis,spin));return shape;}).build());
 }

}
