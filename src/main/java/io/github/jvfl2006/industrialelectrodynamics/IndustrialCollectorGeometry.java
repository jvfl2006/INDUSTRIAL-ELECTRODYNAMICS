package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One registered AC_STAR pickup and one native electrical device, enlarged
 * visually to 5x4x3 blocks. Four independent A/B/C/N terminals are physically
 * far apart but share the pickup's anchor BlockPos.
 */
final class IndustrialCollectorGeometry {
    static final double WIDTH=5,HEIGHT=4,DEPTH=3;
    private static final double[] MODEL_X={2,6,10,14};
    private static final int[] COLOR={0xc77d48,0xd0b14d,0x9a4f4f,0x82959d};
    private IndustrialCollectorGeometry(){}
    static double lateral(int port) {
        if(port<0||port>=4)throw new IllegalArgumentException("phase");
        return .5 + WIDTH*(MODEL_X[port]/16.0-.5);
    }
    static IedTerminalBox terminal(Direction.Axis axis,int port) {
        double width=lateral(port), x=axis==Direction.Axis.X?.5:width;
        double z=axis==Direction.Axis.X?1.0-width:.5;
        return new IedTerminalBox(Component.literal(port==3?"N":"Phase "+(char)('A'+port)),
            (x-.23)*16, 3.48*16, (z-.29)*16,
            (x+.23)*16, 3.96*16, (z+.29)*16).withColor(COLOR[port]);
    }
    static IedTerminalBox[] terminals(Direction.Axis axis) {
        var all=new IedTerminalBox[4];
        for(int i=0;i<4;i++)all[i]=terminal(axis,i);
        return all;
    }
    static AABB bounds(Direction.Axis axis) {
        return axis==Direction.Axis.X?new AABB(-1,0,-2,2,4,3):new AABB(-2,0,-1,3,4,2);
    }
    static VoxelShape shape(Direction.Axis axis){
        var b=bounds(axis);return Shapes.box(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ);
    }
}
