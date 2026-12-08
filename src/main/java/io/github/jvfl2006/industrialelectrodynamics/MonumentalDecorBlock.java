package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;

/** Architectural-only modules. Model boxes and physical outline share identical
 * authored block-local coordinates; no solver device or electrical terminals. */
final class MonumentalDecorBlock extends IndustrialPartBlock {
    private final VoxelShape[] outlines=new VoxelShape[4];
    static boolean supports(String id){return switch(id){case "uhv_tank_cladding","uhv_gantry_column","uhv_cooling_facade","uhv_service_deck"->true;default->false;};}
    MonumentalDecorBlock(Properties p,String id){
        super(p,id);
        double[][] boxes=switch(id){
            case "uhv_tank_cladding" -> new double[][]{{0,0,12,16,16,16},{0,0,10,16,2,12},{0,14,10,16,16,12},{1,2,10,2.5,14,12},{5,2,10,6.5,14,12},{9,2,10,10.5,14,12},{13,2,10,14.5,14,12},{5,5,9,11,11,10},{6,7,8,10,9,9}};
            case "uhv_gantry_column" -> new double[][]{{0,0,0,16,2,16},{0,14,0,16,16,16},{3,2,3,13,14,13},{1,2,1,4,14,4},{12,2,1,15,14,4},{1,2,12,4,14,15},{12,2,12,15,14,15},{0,7,0,16,9,16},{1,2,1,3,3,3},{13,2,1,15,3,3},{1,2,13,3,3,15},{13,2,13,15,3,15}};
            case "uhv_cooling_facade" -> new double[][]{{1,1,13,15,15,16},{0,0,2,16,2,16},{0,14,2,16,16,16},{1,2,2,2,14,13},{3.4,2,2,4.4,14,13},{5.8,2,2,6.8,14,13},{8.2,2,2,9.2,14,13},{10.6,2,2,11.6,14,13},{13,2,2,14,14,13},{0,2,0,16,4,2},{0,12,0,16,14,2},{0,4,0,2,12,2},{14,4,0,16,12,2}};
            case "uhv_service_deck" -> new double[][]{{0,0,0,16,2,16},{0,0,0,2,3,16},{14,0,0,16,3,16},{2,0,0,14,3,1},{2,0,15,14,3,16},{2,2,2,14,2.5,2.7},{2,2,5,14,2.5,5.7},{2,2,8,14,2.5,8.7},{2,2,11,14,2.5,11.7}};
            default -> throw new IllegalArgumentException(id);
        };
        for(int k=0;k<4;k++){
            VoxelShape result=Shapes.empty();
            for(double[] b:boxes){
                double x0=b[0],x1=b[3],z0=b[2],z1=b[5];
                for(int j=0;j<k;j++){double nx0=16-z1,nx1=16-z0;z0=x0;z1=x1;x0=nx0;x1=nx1;}
                result=Shapes.or(result,box(x0,b[1],z0,x1,b[4],z1));
            }
            outlines[k]=result.optimize();
        }
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return outlines[switch(s.getValue(FACING)){case NORTH->0;case EAST->1;case SOUTH->2;case WEST->3;default->throw new IllegalStateException();}];
    }
}
