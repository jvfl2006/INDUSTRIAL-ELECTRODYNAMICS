package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.*;

/** Shared block-local collision geometry for architectural game models. */
final class MonumentalShapes {
    private MonumentalShapes(){}
    static int index(Direction facing){
        return switch(facing){case NORTH->0;case EAST->1;case SOUTH->2;case WEST->3;default->throw new IllegalArgumentException("horizontal facing required");};
    }
    static VoxelShape[] horizontal(double[][] boxes){
        var result=new VoxelShape[4];
        for(int k=0;k<4;k++){
            VoxelShape shape=Shapes.empty();
            for(double[] b:boxes){
                double x0=b[0],x1=b[3],z0=b[2],z1=b[5];
                for(int j=0;j<k;j++){double nx0=16-z1,nx1=16-z0;z0=x0;z1=x1;x0=nx0;x1=nx1;}
                shape=Shapes.or(shape,Block.box(x0,b[1],z0,x1,b[4],z1));
            }
            result[k]=shape.optimize();
        }
        return result;
    }
}
