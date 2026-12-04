package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection;

/** Shared loaded/detached ground policy. Missing legacy quality never implies a ground. */
final class SourceEarthReference {
    private SourceEarthReference(){}
    static double quality(CompoundTag cfg){
        double q=cfg.getDouble("EarthQuality");
        return Double.isFinite(q)&&q>0&&q<=1?q:0;
    }
    static double resistance(boolean grounded,double q){
        return grounded&&Double.isFinite(q)&&q>0&&q<=1?2/q:GridProtection.OPEN_R;
    }
}
