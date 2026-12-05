package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection;

/** Last verified terrain sample. Missing or invalid legacy data never grounds
 * a circuit. Detached electrodes retain the last sample without loading terrain. */
record GroundElectrodeState(double quality,boolean sampled) {
    static final GroundElectrodeState UNKNOWN=new GroundElectrodeState(0,false);
    GroundElectrodeState {
        if(!Double.isFinite(quality)||quality<0||quality>1||(!sampled&&quality!=0))
            throw new IllegalArgumentException("invalid earth sample");
    }
    boolean valid(){return sampled&&quality>0;}
    double resistance(){return valid()?GridKind.GROUND.resistance/Math.max(.05,quality):GridProtection.OPEN_R;}
    static GroundElectrodeState read(CompoundTag grid){
        if(!grid.getBoolean("earthSampled"))return UNKNOWN;
        if(!grid.contains("earthQuality",99))throw new IllegalArgumentException("missing earth quality");
        return new GroundElectrodeState(grid.getDouble("earthQuality"),true);
    }
    void write(CompoundTag grid){grid.putDouble("earthQuality",quality);grid.putBoolean("earthSampled",sampled);}
}
