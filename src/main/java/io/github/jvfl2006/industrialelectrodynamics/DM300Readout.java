package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.DM300Math;
final class DM300Readout {
    static CompoundTag status(DM300Mode mode,String state){var out=new CompoundTag();out.putString("mode",mode.name());out.putString("status",state);return out;}
    static void passive(CompoundTag out,DM300Mode mode,DM300Math.Reading r,double vr,double ir){
            double value=mode.value(r);
            double scale=switch(mode){case DCV,ACV,AC_DC_V,PEAK_V->vr;case DCA,ACA,AC_DC_I,PEAK_I,SHUNT_DC,SHUNT_AC->ir;case WATTS,VA,VAR,ENERGY->vr*ir;case IMPEDANCE->vr/ir;default->1;};
            boolean overload=mode.probes&&(r.peakV()>Math.sqrt(2)*1500||r.vac()>1500||Math.abs(r.vdc())>2000)||mode.clamp&&(r.peakI()>Math.sqrt(2)*2000||r.irms()>2000)||Math.abs(value)>mode.limit;
            if(mode.shunt()&&r.irms()>20)out.putString("status","FUSE");
            else if(overload)out.putString("status","OL");
            else if(!Double.isFinite(value)||!Double.isFinite(value*scale))out.putString("status","NO SIGNAL / BANDWIDTH");
            else {out.putDouble("value",value*scale);out.putDouble("raw",value);out.putBoolean("valid",true);}
            out.putDouble("dt",r.dt());out.putInt("samples",r.samples());out.putDouble("v",r.vrms());out.putDouble("i",r.irms());
            out.putDouble("p",r.watts());out.putDouble("s",r.va());out.putInt("harmonics",r.spectral().harmonics());
    }
    static CompoundTag active(DM300Mode mode,String status,double value,double volts,double amps,double hz){
        var out=status(mode,status);
        if(status.equals("TEST OK")&&Double.isFinite(value)){out.putBoolean("valid",true);out.putDouble("value",value);out.putDouble("raw",value);}
        out.putDouble("testV",volts);out.putDouble("testI",amps);out.putDouble("testHz",hz);return out;
    }
}
