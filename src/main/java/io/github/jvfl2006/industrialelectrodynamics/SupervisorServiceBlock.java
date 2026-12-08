package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import java.util.OptionalInt;

/** A purely virtual gameplay upgrade. Orientation assigns it to exactly
 * one adjacent console. No electrical terminals or physical design model. */
final class SupervisorServiceBlock extends IndustrialPartBlock {
    SupervisorServiceBlock(Properties p){super(p,"uhv_thermal_service");}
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
