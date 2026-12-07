package io.github.jvfl2006.industrialelectrodynamics.base;
import java.util.EnumMap;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
/** Native rotations around the center of the block, preserving the union of every AABB. */
public final class IedVoxelShaper {
    private final EnumMap<Direction,VoxelShape> shapes=new EnumMap<>(Direction.class);
    private IedVoxelShaper(){}
    public static IedVoxelShaper forHorizontal(VoxelShape shape,Direction initial){
        if(initial.getAxis()==Direction.Axis.Y)throw new IllegalArgumentException("horizontal reference");
        var out=new IedVoxelShaper();
        var dir=initial; var current=shape;
        for(int i=0;i<4;i++){
            out.shapes.put(dir,current);
            var next=Shapes.empty();
            for(var b:current.toAabbs())
                next=Shapes.or(next,Shapes.box(1-b.maxZ,b.minY,b.minX,1-b.minZ,b.maxY,b.maxX));
            current=next;dir=dir.getClockWise();
        }
        return out;
    }
    public IedVoxelShaper withVerticalShapes(VoxelShape down,VoxelShape up){
        shapes.put(Direction.DOWN,down);shapes.put(Direction.UP,up);return this;
    }
    public VoxelShape get(Direction facing){return shapes.getOrDefault(facing,Shapes.block());}
}
