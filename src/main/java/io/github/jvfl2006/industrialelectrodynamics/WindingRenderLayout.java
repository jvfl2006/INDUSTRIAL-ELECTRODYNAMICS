package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingCrossSection.Cell;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingGeometry;

/** Client visual projection of the same parent-facing mounting rules as the
 * native supervisor. Never admits a device or edits the electrical graph. */
final class WindingRenderLayout {
    private static Level cachedLevel;
    private static long cachedTick=Long.MIN_VALUE;
    private static final Map<BlockPos,Set<Cell>> cache=new HashMap<>();
    private WindingRenderLayout(){}
    static Set<Cell> cells(IedDeviceBlockEntity e){
        var level=e.getLevel();var anchor=e.getBlockPos();
        if(level==null)return Set.of(new Cell(0,0));
        long tick=level.getGameTime();
        if(level!=cachedLevel||tick!=cachedTick){cache.clear();cachedLevel=level;cachedTick=tick;}
        return cache.computeIfAbsent(anchor,p->scan(level,p,e.getBlockState().getValue(CoilGeometry.AXIS_DIRECTION),
            e.getBlockState().getValue(CoilGeometry.PORT_ROTATION)));
    }
    static Set<Cell> scan(Level level,BlockPos anchor,Direction axis,int spin){
        var found=new HashSet<BlockPos>();var pending=new ArrayDeque<BlockPos>();
        found.add(anchor);pending.add(anchor);
        var x=PortGeometry.point(16,8,8,axis,spin);
        var z=PortGeometry.point(8,8,16,axis,spin);
        var cells=new HashSet<Cell>();
        while(!pending.isEmpty()){
            var p=pending.removeFirst();
            int dx=p.getX()-anchor.getX(),dy=p.getY()-anchor.getY(),dz=p.getZ()-anchor.getZ();
            cells.add(new Cell((dx*(x[0]-8)+dy*(x[1]-8)+dz*(x[2]-8))/8,
                (dx*(z[0]-8)+dy*(z[1]-8)+dz*(z[2]-8))/8));
            for(var face:Direction.values()){
                if(face.getAxis()==axis.getAxis())continue;
                var q=p.relative(face);if(found.contains(q))continue;
                var s=NativeLoadedWorld.state(level,q);
                if(s==null||!s.is(LabRegistry.PARTS.get("uhv_winding_extension").get())||
                    s.getValue(UhvCorePackBlock.FACING)!=face.getOpposite())continue;
                if(found.size()>=WindingGeometry.MAX_WINDING_CELLS)continue;
                found.add(q);pending.addLast(q);
            }
        }
        return Set.copyOf(cells);
    }
}
