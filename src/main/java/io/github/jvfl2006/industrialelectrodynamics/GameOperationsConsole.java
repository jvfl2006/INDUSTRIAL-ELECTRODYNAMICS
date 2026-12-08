package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;

/** Read-only in-game operations station, not a source or solver component. */
final class GameOperationsConsole extends IndustrialPartBlock {
    private final VoxelShape[] shape;
    GameOperationsConsole(Properties p,String id){
        super(p,id);
        if(!supports(id))throw new IllegalArgumentException("unknown operations console");
        shape=MonumentalShapes.horizontal(new double[][]{{0,0,1,16,2,15},{1,2,3,15,15,15},{1,14.5,2,15,16,15},{2,4,1,14,13.5,3},{3,8,0.5,13,12.5,1},{3,4,0.5,13,7,1},{1,2,2,2,14,3},{14,2,2,15,14,3},{3,2.5,0,6,3.5,1},{7,2.5,0,9,3.5,1},{10,2.5,0,13,3.5,1},{2,3,15,3,12,16},{4.5,3,15,5.5,12,16},{7,3,15,8,12,16},{9.5,3,15,10.5,12,16},{12,3,15,13,12,16}});
    }
    static boolean supports(String id){return "conversion_operations_console".equals(id)||"substation_operations_console".equals(id);}
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return shape[MonumentalShapes.index(s.getValue(FACING))];
    }
}
