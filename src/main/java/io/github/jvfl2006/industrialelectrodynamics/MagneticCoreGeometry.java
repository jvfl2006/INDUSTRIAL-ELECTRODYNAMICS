package io.github.jvfl2006.industrialelectrodynamics;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Occupancy rule shared by block geometry and the magnetic structure scan.
 * No block registry access; usable in isolated geometry regression tests. */
final class MagneticCoreGeometry {
    private MagneticCoreGeometry(){}
    static boolean solidAt(BlockPos p,Predicate<BlockPos> core){
        for(Direction a:Direction.values())for(Direction b:Direction.values()){
            if(a.getAxis().ordinal()>=b.getAxis().ordinal())continue;
            if(core.test(p.relative(a))&&core.test(p.relative(b))&&core.test(p.relative(a).relative(b)))return true;
        }
        return false;
    }
}
