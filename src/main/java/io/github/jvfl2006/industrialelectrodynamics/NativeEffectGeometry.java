package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import java.util.List;

/** Local terminal geometry; no network or chunk loading. */
final class NativeEffectGeometry {
    static IedTerminalBox terminal(Level level,BlockPos pos,int index){
        if(!level.hasChunkAt(pos))return null;
        var s=level.getBlockState(pos);
        return s.getBlock() instanceof IedElectricBlock&&s.getBlock() instanceof IedTerminalProvider terminals?terminals.nativeTerminal(s,index):null;
    }
    static Vec3 point(Level level,BlockPos pos,int index){
        var t=terminal(level,pos,index);return t==null?null:t.getOrigin().add(pos.getX(),pos.getY(),pos.getZ());
    }
    static boolean touches(IedTerminalBox terminal,BlockPos pos,AABB box){
        if(terminal==null)return false;
        for(var shape:terminal.getShape().toAabbs())if(shape.move(pos).intersects(box))return true;
        return false;
    }
    private NativeEffectGeometry(){}
}
