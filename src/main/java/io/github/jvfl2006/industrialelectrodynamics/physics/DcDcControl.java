package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Averaged fictional game converter control, independent of world state. */
public final class DcDcControl {
    private DcDcControl(){}
    public enum Rating {
        COMPACT(1000,100,20000,.94,2000,12),
        INDUSTRIAL(10000,1000,1000000,.97,100000,400);
        public final double volts,amps,watts,efficiency,thermalCapacity,cooling;
        Rating(double v,double a,double w,double e,double c,double k){
            volts=v;amps=a;watts=w;efficiency=e;thermalCapacity=c;cooling=k;
        }
        public double capacity(){return watts*.1;}
    }
    public record Command(double target,double outputLimit,double inputLimit){}
    public static Command command(Rating r,boolean enabled,double inputV,double target,double currentLimit,double powerLimit,double stored,double demand,double temperature,double dt){
        if(!enabled||!Double.isFinite(inputV)||inputV<=0||inputV>r.volts||!Double.isFinite(dt)||dt<=0||
           !Double.isFinite(target)||target<=0||target>r.volts||!Double.isFinite(currentLimit)||currentLimit<0||
           !Double.isFinite(powerLimit)||powerLimit<0||!Double.isFinite(stored)||stored<0||
           !Double.isFinite(demand)||!Double.isFinite(temperature))return new Command(0,0,0);
        double derate=Math.max(0,Math.min(1,(100-temperature)/30));
        double power=Math.min(r.watts,powerLimit)*derate;
        double out=Math.min(Math.min(r.amps,currentLimit)*derate,Math.min(power/target,stored*r.efficiency/(target*dt)));
        double desired=Math.max(0,demand/r.efficiency+(r.capacity()*.5-stored)/.2);
        double in=Math.min(r.amps*derate,Math.min(power,desired)/inputV);
        return new Command(target,Math.max(0,out),Math.max(0,in));
    }
    public static double temperature(Rating r,double old,double lossJ,double dt){
        if(!Double.isFinite(old)||!Double.isFinite(lossJ)||lossJ<0||!Double.isFinite(dt)||dt<=0)return old;
        return old+(20-old+lossJ/(dt*r.cooling))*(-Math.expm1(-r.cooling*dt/r.thermalCapacity));
    }
}
