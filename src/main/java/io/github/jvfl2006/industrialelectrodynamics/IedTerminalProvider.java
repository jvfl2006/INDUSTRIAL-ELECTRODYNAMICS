package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Backend-neutral terminal geometry contract. No network, node or PG type. */
public interface IedTerminalProvider {
    int terminalCount();
    IedTerminalBox nativeTerminal(BlockState state,int index);
    /** Logical owner of a physical terminal. Sections never own electrical nodes. */
    default net.minecraft.core.BlockPos nativeMaster(net.minecraft.core.BlockPos pos,BlockState state){return pos;}
    /** Physical footprint cell holding this logical terminal. */
    default net.minecraft.core.BlockPos nativeTerminalCell(net.minecraft.core.BlockPos pos,BlockState state,int index){return pos;}
    default boolean acceptsNativeCable(BlockState state,NativeCableMaterial material){return terminalCount()>0;}
    default int nativeTerminalIndexAt(BlockState state,Vec3 point){
        for(int i=0;i<terminalCount();i++){
            var terminal=nativeTerminal(state,i);
            if(terminal!=null&&terminal.check(point))return i;
        }
        return -1;
    }
}
