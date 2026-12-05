package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
final class TransformerConductorGeometry {
 private TransformerConductorGeometry(){}
 private static final int[] INNER={5,0,5,11,2,11},OUTER={5,14,5,11,16,11};
 private static final int[] FLANGE={1,4,1,15,6,15},INSULATOR={3,2,3,13,14,13},BAR={6,2,6,10,14,10};
 static void initialize(IedDeviceBlock block,boolean bushing){
   block.setTerminalCollection(IedTerminalCollection.builder(block)
    .forAllStates(s->{Direction axis=s.getValue(FACING);return new IedTerminalBox[]{
       PortGeometry.terminal(bushing?"INNER / WINDING":"A",0xd29851,INNER,axis,0),
       PortGeometry.terminal(bushing?"OUTER / LINE":"B",0xd8bd79,OUTER,axis,0)};})
    .withShapeMapper(s->{Direction axis=s.getValue(FACING);var ends=Shapes.or(PortGeometry.shape(INNER,axis,0),PortGeometry.shape(OUTER,axis,0));
       return bushing?Shapes.or(ends,PortGeometry.shape(FLANGE,axis,0),PortGeometry.shape(INSULATOR,axis,0)):Shapes.or(ends,PortGeometry.shape(BAR,axis,0));}).build());
 }

}
