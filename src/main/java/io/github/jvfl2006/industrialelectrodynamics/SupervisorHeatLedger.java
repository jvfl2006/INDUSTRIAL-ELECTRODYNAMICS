package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;

/** Only retained and released energy are independently accumulated.
 * Their sum is the total accepted heat; both use compensated accumulation. */
final class SupervisorHeatLedger {
    private static final int ACCOUNTING_VERSION=2;
    private static final double LEGACY_RELATIVE_TOLERANCE=1e-5;
    private double retained,released,retainedCorrection,releasedCorrection;
    private int serviceUnits;
    private CompoundTag rejected;

    SupervisorHeatLedger(CompoundTag t){
        double accepted=read(t,"accepted");
        retained=read(t,"retained");released=read(t,"released");
        if(t.contains("serviceUnits")&&!t.contains("serviceUnits",3))throw new IllegalArgumentException("invalid service count");
        setServiceUnits(t.getInt("serviceUnits"));
        boolean current=t.contains("accountingVersion");
        if(current&&(!t.contains("accountingVersion",3)||t.getInt("accountingVersion")!=ACCOUNTING_VERSION))
            throw new IllegalArgumentException("invalid heat accounting version");
        double total=retained+released;
        if(!Double.isFinite(total))throw new IllegalArgumentException("invalid virtual heat total");
        double tolerance=current?0:Math.max(1e-8,Math.max(accepted,total)*LEGACY_RELATIVE_TOLERANCE);
        if(Math.abs(accepted-total)>tolerance)throw new IllegalArgumentException("invalid virtual heat ledger");
        if(current){
            retainedCorrection=correction(t,"retainedCorrection",retained);
            releasedCorrection=correction(t,"releasedCorrection",released);
        }
        // Legacy drift is reconciled without resetting temperature or cooling.
    }
    static SupervisorHeatLedger restoreForSupervisor(CompoundTag t){
        try{return new SupervisorHeatLedger(t);}
        catch(IllegalArgumentException ex){
            var isolated=new SupervisorHeatLedger(new CompoundTag());
            isolated.rejected=t.copy();
            com.mojang.logging.LogUtils.getLogger().warn("IED isolated supervisor thermal ledger: {}",ex.getMessage());
            return isolated;
        }
    }
    boolean faulted(){return rejected!=null;}
    private static double read(CompoundTag t,String key){
        double v=t.getDouble(key);
        if(t.contains(key)&&(!t.contains(key,99)||!Double.isFinite(v)||v<0))
            throw new IllegalArgumentException("invalid virtual heat");
        return v;
    }
    private static double correction(CompoundTag t,String key,double sum){
        double v=t.getDouble(key);
        if(t.contains(key)&&(!t.contains(key,99)||!Double.isFinite(v)||Math.abs(v)>Math.ulp(sum)))
            throw new IllegalArgumentException("invalid virtual heat correction");
        return v;
    }
    void accept(double j){
        if(faulted())throw new IllegalStateException("isolated supervisor heat ledger");
        if(!Double.isFinite(j)||j<0)throw new ArithmeticException("invalid virtual heat increment");
        if(j==0)return;
        double y=j-retainedCorrection,next=retained+y;
        double c=(next-retained)-y;
        if(!Double.isFinite(next)||next<0||!Double.isFinite(next+released))
            throw new ArithmeticException("invalid virtual heat increment");
        retained=next;retainedCorrection=c;
    }
    void setServiceUnits(int units){
        if(units<0||units>4)throw new IllegalArgumentException("invalid game service count");
        serviceUnits=units;
    }
    int serviceUnits(){return serviceUnits;}
    void advance(){advance(true);}
    void advance(boolean formed){
        if(faulted())return;
        double transfer=retained*.002*(1+(formed?serviceUnits:0));
        if(transfer==0)return;
        double y=-transfer-retainedCorrection,nextRetained=retained+y;
        double nextRetainedCorrection=(nextRetained-retained)-y;
        double z=transfer-releasedCorrection,nextReleased=released+z;
        double nextReleasedCorrection=(nextReleased-released)-z;
        if(nextRetained<0||!Double.isFinite(nextRetained)||!Double.isFinite(nextReleased)||!Double.isFinite(nextRetained+nextReleased))
            throw new ArithmeticException("invalid virtual cooling transfer");
        retained=nextRetained;retainedCorrection=nextRetainedCorrection;
        released=nextReleased;releasedCorrection=nextReleasedCorrection;
    }
    double accepted(){return retained+released;}
    double retained(){return retained;}
    double released(){return released;}
    CompoundTag save(){
        if(faulted())return rejected.copy();
        var t=new CompoundTag();
        t.putDouble("accepted",accepted());t.putDouble("retained",retained);t.putDouble("released",released);
        t.putInt("serviceUnits",serviceUnits);t.putInt("accountingVersion",ACCOUNTING_VERSION);
        t.putDouble("retainedCorrection",retainedCorrection);t.putDouble("releasedCorrection",releasedCorrection);
        return t;
    }
}
