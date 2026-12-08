package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;

/** Virtual heat bookkeeping for gameplay. Converts already counted copper
 * losses into a decaying game reservoir, with no new electrical power draw.
 * Not a physical temperature, materials or equipment-sizing model. */
final class SupervisorHeatLedger {
    private double accepted,retained,released;
    SupervisorHeatLedger(CompoundTag t){
        accepted=read(t,"accepted");retained=read(t,"retained");released=read(t,"released");
        if(Math.abs(accepted-retained-released)>Math.max(1e-8,accepted*1e-10))
            throw new IllegalArgumentException("invalid virtual heat ledger");
    }
    private static double read(CompoundTag t,String key){
        double v=t.getDouble(key);
        if(t.contains(key)&&(!t.contains(key,99)||!Double.isFinite(v)||v<0))
            throw new IllegalArgumentException("invalid virtual heat");
        return v;
    }
    void accept(double j){
        if(!Double.isFinite(j)||j<0||!Double.isFinite(accepted+j)||!Double.isFinite(retained+j))
            throw new IllegalArgumentException("invalid virtual heat increment");
        accepted+=j;retained+=j;
    }
    void advance(){
        // Fixed gameplay decay per completed game tick, independent of the
        // electrical substep count. Suspended islands never call endTick.
        double transfer=retained*.002;
        retained-=transfer;released+=transfer;
    }
    double accepted(){return accepted;}
    double retained(){return retained;}
    double released(){return released;}
    CompoundTag save(){
        var t=new CompoundTag();t.putDouble("accepted",accepted);t.putDouble("retained",retained);t.putDouble("released",released);return t;
    }
}
