package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;

/** Virtual heat bookkeeping for gameplay. Converts already counted copper
 * losses into a decaying game reservoir, with no new electrical power draw.
 * Not a physical temperature, materials or equipment-sizing model. */
final class SupervisorHeatLedger {
    private double accepted,retained,released;
    private int serviceUnits;
    SupervisorHeatLedger(CompoundTag t){
        accepted=read(t,"accepted");retained=read(t,"retained");released=read(t,"released");
        if(t.contains("serviceUnits")&&!t.contains("serviceUnits",3))throw new IllegalArgumentException("invalid service count");
        setServiceUnits(t.getInt("serviceUnits"));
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
    void setServiceUnits(int units){
        if(units<0||units>4)throw new IllegalArgumentException("invalid game service count");
        serviceUnits=units;
    }
    int serviceUnits(){return serviceUnits;}
    void advance(){advance(true);}
    void advance(boolean formed){
        // Game-only upgrade modifier, not an equipment performance curve.
        // Independent of electrical substeps and electrical output ratings.
        double transfer=retained*.002*(1+(formed?serviceUnits:0));
        retained-=transfer;released+=transfer;
    }
    double accepted(){return accepted;}
    double retained(){return retained;}
    double released(){return released;}
    CompoundTag save(){
        var t=new CompoundTag();t.putDouble("accepted",accepted);t.putDouble("retained",retained);t.putDouble("released",released);t.putInt("serviceUnits",serviceUnits);return t;
    }
}
