package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.*;
import java.util.OptionalInt;

/** A purely virtual gameplay upgrade. Orientation assigns it to exactly
 * one adjacent console. No electrical terminals or physical design model. */
final class SupervisorServiceBlock extends IndustrialPartBlock {
    private final VoxelShape[] outlines;
    SupervisorServiceBlock(Properties p){
        super(p,"uhv_thermal_service");
        outlines=MonumentalShapes.horizontal(new double[][]{{0,0,1,16,2,15},{1,2,2,15,14,14},{1,14,2,15,16,14},{3,9,1,13,13,2},{3,10,0,13,12,1},{4,4,1,12,8,2},{4,4.5,0,5,7.5,1},{6,4.5,0,7,7.5,1},{8,4.5,0,9,7.5,1},{10,4.5,0,11,7.5,1},{2,2,3,3,14,13},{13,2,3,14,14,13},{5,3,13,11,13,16}});
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return outlines[MonumentalShapes.index(s.getValue(FACING))];
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var face=c.getClickedFace();
        return defaultBlockState().setValue(FACING,face.getAxis().isHorizontal()?face.getOpposite():c.getHorizontalDirection().getOpposite());
    }
    static OptionalInt count(ServerLevel level,BlockPos console){
        int units=0;
        for(var face:Direction.Plane.HORIZONTAL){
            var s=NativeLoadedWorld.state(level,console.relative(face));
            if(s==null)return OptionalInt.empty();
            if(s.getBlock() instanceof SupervisorServiceBlock&&s.getValue(FACING)==face.getOpposite())units++;
        }
        return OptionalInt.of(units);
    }
}
