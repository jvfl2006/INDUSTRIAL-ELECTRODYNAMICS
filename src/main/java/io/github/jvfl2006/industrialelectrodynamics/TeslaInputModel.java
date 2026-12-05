package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.CompoundTag;

/** Identical passive input law for both backends. A reserved RF discharge
 * leaves the reservoir once and must be drained or rejected exactly once. */
final class TeslaInputModel {
    final TeslaController controller;
    private double voltageSquare,commandG=1/GridProtection.OPEN_R,pending;
    private boolean measured,sampled;
    private double demand;
    private TeslaController.State state;
    TeslaInputModel(TeslaController c){controller=c;}
    synchronized void demandW(double w){demand=Double.isFinite(w)?Math.max(0,Math.min(1e8,w)):0;}
    synchronized TeslaController.State state(){return state;}
    synchronized boolean takeSampled(){boolean s=sampled;sampled=false;return s;}
    synchronized double drain(){double j=pending;pending=0;return j;}
    synchronized void rejectPending(){controller.rejectDischarge(drain());}
    synchronized double prepare(double dt){
        if(!Double.isFinite(dt)||dt<=0)return 1/commandG;
        double desired=1/controller.resistance(measured?Math.sqrt(voltageSquare):0,demand);
        commandG=desired<commandG?desired:commandG+(desired-commandG)*(-Math.expm1(-dt/.05));
        return 1/commandG;
    }
    synchronized void sample(double v,double i,double dt){
        state=controller.sample(v,i,dt,demand*dt);
        if(Double.isFinite(v)&&Double.isFinite(dt)&&dt>0&&Double.isFinite(v*v)){
            if(!measured&&Math.abs(v)>=1){voltageSquare=v*v;measured=true;}
            else if(measured)voltageSquare+=(v*v-voltageSquare)*(-Math.expm1(-dt/.1));
        }
        pending+=state.dischargeJ();sampled=true;
    }
    synchronized void endWithoutWorld(){
        if(!takeSampled())controller.sample(0,0,.05,0);
        rejectPending();
    }
    synchronized CompoundTag save(){
        var t=new CompoundTag();t.putDouble("VoltageSquare",voltageSquare);t.putDouble("Conductance",commandG);
        t.putBoolean("Measured",measured);t.putDouble("PendingJ",pending);return t;
    }
    synchronized void load(CompoundTag t){
        double v=t.getDouble("VoltageSquare"),g=t.getDouble("Conductance"),j=t.getDouble("PendingJ");
        if(!t.contains("Conductance",99)){v=0;g=1/GridProtection.OPEN_R;j=0;}
        if(!Double.isFinite(v)||v<0||!Double.isFinite(g)||g<1/GridProtection.OPEN_R||g>10||!Double.isFinite(j)||j<0||j>1e12)
            throw new IllegalArgumentException("invalid Tesla input checkpoint");
        voltageSquare=v;commandG=g;pending=j;measured=t.getBoolean("Measured");sampled=false;demand=0;state=null;
    }
}
