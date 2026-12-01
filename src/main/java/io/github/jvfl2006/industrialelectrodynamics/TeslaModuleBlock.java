package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;
/** Baked custom geometry; winding bands are replicated by ordinary block-state updates. */
final class TeslaModuleBlock extends Block {
 enum Role { BASE, PRIMARY, SECONDARY, TOP }
 static final IntegerProperty BANDS=IntegerProperty.create("bands",0,16);
 final Role role;
 TeslaModuleBlock(Properties p,Role role){super(p);this.role=role;registerDefaultState(defaultBlockState().setValue(BANDS,4));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(BANDS);}
 @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
  return switch(role){
   case PRIMARY->box(0,0,0,16,10,16);
   case BASE->Shapes.or(box(0,0,0,16,4,16),box(2,4,2,14,8,14),box(4,8,4,12,16,12));
   case SECONDARY->box(2,0,2,14,16,14);
   case TOP->Shapes.or(box(5,0,5,11,7,11),box(1,7,1,15,14,15),box(6,14,6,10,16,10));
  };
 }
 @Override public PushReaction getPistonPushReaction(BlockState s){return PushReaction.BLOCK;}
}
