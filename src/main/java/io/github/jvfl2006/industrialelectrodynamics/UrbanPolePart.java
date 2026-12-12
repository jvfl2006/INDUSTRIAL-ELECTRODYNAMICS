package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;
/** Stackable structural pieces, no implicit electrical conductor. */
final class UrbanPolePart extends IndustrialPartBlock{
 private final VoxelShape[] shapes;
 UrbanPolePart(Properties p,String id){super(p,id);shapes=MonumentalShapes.horizontal(switch(id){
 case "urban_concrete_pole" -> new double[][]{{5,0,5,11,16,11},{5,1,5,11,2,11},{6,4,4,10,5,5},{6,12,4,10,13,5}};
 case "urban_wood_pole" -> new double[][]{{5,0,5,11,16,11},{4,1,4,12,2,12},{4,13,4,12,14,12}};
 case "urban_crossarm" -> new double[][]{{0,7,6,16,10,10},{6,3,5,10,7,11},{5,10,5,11,11,11},{1,10,7,3,11,9},{13,10,7,15,11,9}};
 case "urban_street_bracket" -> new double[][]{{5,4,13,11,12,16},{7,7,2,9,9,13},{6,8,1,10,10,4},{6,5,14,10,6,16}};
 case "urban_transformer_bracket" -> new double[][]{{2,2,13,14,5,16},{2,5,1,5,7,14},{11,5,1,14,7,14},{2,1,13,5,2,16},{11,1,13,14,2,16}};
 default->throw new IllegalArgumentException(id);});}
 @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return shapes[MonumentalShapes.index(s.getValue(FACING))];}
}
