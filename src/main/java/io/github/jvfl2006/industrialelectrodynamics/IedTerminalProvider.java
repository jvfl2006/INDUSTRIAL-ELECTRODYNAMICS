package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Backend-neutral terminal geometry contract. No network, node or PG type. */
public interface IedTerminalProvider {
    int terminalCount();
    IedTerminalBox nativeTerminal(BlockState state,int index);
    default int nativeTerminalIndexAt(BlockState state,Vec3 point){
        for(int i=0;i<terminalCount();i++){
            var terminal=nativeTerminal(state,i);
            if(terminal!=null&&terminal.check(point))return i;
        }
        return -1;
    }
}
