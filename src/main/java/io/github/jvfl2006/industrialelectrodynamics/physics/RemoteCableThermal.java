package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Detached counterpart of the pinned PG wire thermal tick. No entity reference.
 * Input current is the native solved part sample (not a guaranteed RMS window).
 */
public final class RemoteCableThermal {
    private RemoteCableThermal(){}
    public static final double OPEN_R=1e9;
    public record State(CableProfile profile,double length,double temperature,double capacity,double cooling,
                        double ambient,double threshold,int overheatTicks,int limit,
                        boolean insulationFailed,boolean conductorFailed,int paidItems) {
        public State(CableProfile profile,double length,double temperature,double capacity,double cooling,double ambient,double threshold,int overheatTicks,int limit,boolean insulationFailed,boolean conductorFailed){
            this(profile,length,temperature,capacity,cooling,ambient,threshold,overheatTicks,limit,insulationFailed,conductorFailed,0);
        }
        public State {
            if(profile==null||!Double.isFinite(length)||length<=0||!Double.isFinite(temperature)||
                !Double.isFinite(capacity)||capacity<=0||!Double.isFinite(cooling)||cooling<0||
                !Double.isFinite(ambient)||!Double.isFinite(threshold)||threshold<=ambient||
                overheatTicks<0||limit<1||overheatTicks>limit||(profile.legacy()?(paidItems<1||paidItems>65536):paidItems!=0))
                throw new IllegalArgumentException("invalid cable thermal state");
        }
        public double resistance(){return conductorFailed?OPEN_R:profile.legacy()?profile.paidResistance(paidItems):profile.resistance(length,temperature);}
    }
    /** All accepted current samples contribute I²t. Integrate C*dT/dt=P-G*(T-Ta)
     * exactly for constant average Joule input over the game tick. */
    public static State advanceSurge(State s,double ampSquaredSeconds,double dt,boolean enabled){
        if(!enabled||s.conductorFailed())return s;
        if(!Double.isFinite(ampSquaredSeconds)||ampSquaredSeconds<0||!Double.isFinite(dt)||dt<=0)
            throw new ArithmeticException("invalid cable I2t sample");
        double heat=ampSquaredSeconds*s.resistance(),rate=s.cooling()/s.capacity();
        double a=-Math.expm1(-rate*dt);
        double t=s.temperature()+(s.ambient()-s.temperature())*a+
            heat/s.capacity()*(rate==0?1:a/(rate*dt));
        if(!Double.isFinite(heat)||!Double.isFinite(t))throw new ArithmeticException("nonfinite cable thermal state");
        int ticks=t>s.threshold()?Math.min(s.limit(),s.overheatTicks()+1):0;
        double melt=s.profile().material==CableProfile.Material.ALUMINIUM?660.3:1084.6;
        boolean failed=t>=melt||ticks>=s.limit();
        return new State(s.profile(),s.length(),t,s.capacity(),s.cooling(),s.ambient(),s.threshold(),
            failed?s.limit():ticks,s.limit(),CableInsulationState.failedAfterHeating(s.profile(),s.insulationFailed(),t),failed,s.paidItems());
    }
    public static State advance(State s,double amps,double dt,boolean enabled){
        if(!enabled||s.conductorFailed())return s;
        if(!Double.isFinite(amps))throw new ArithmeticException("invalid cable current");
        return advanceSurge(s,amps*amps*dt,dt,true);
    }
}
