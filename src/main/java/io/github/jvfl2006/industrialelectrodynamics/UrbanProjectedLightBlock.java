package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
/** Internal, itemless, replaceable light-engine emitter. Scheduled ticks remove expired leases even after restart. */
final class UrbanProjectedLightBlock extends Block {
 static final IntegerProperty LEVEL=IntegerProperty.create("level",1,15);
 UrbanProjectedLightBlock(Properties p){super(p);registerDefaultState(defaultBlockState().setValue(LEVEL,1));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(LEVEL);}
 @Override public RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
 @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return Shapes.empty();}
 @Override public int getLightBlock(BlockState s,BlockGetter w,BlockPos p){return 0;}
 @Override public boolean propagatesSkylightDown(BlockState s,BlockGetter w,BlockPos p){return true;}
 @Override public void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource r){UrbanLightProjection.reconcile(w,p);}
}
