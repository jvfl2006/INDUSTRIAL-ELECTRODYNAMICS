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
    /** Integrate a converged surge window without confusing its last sample with RMS.
     * A conductor reaching its material melting threshold fails in this game model,
     * even when the ordinary overheat timer has not yet expired. */
    public static State advanceSurge(State s,double ampSquaredSeconds,double dt,boolean enabled){
        if(!enabled||s.conductorFailed()||!Double.isFinite(ampSquaredSeconds)||ampSquaredSeconds<0||!Double.isFinite(dt)||dt<=0)return s;
        double energy=ampSquaredSeconds*s.resistance()-s.cooling()*(s.temperature()-s.ambient())*dt;
        double t=s.temperature()+energy/s.capacity();if(!Double.isFinite(t))return s;
        var regular=advance(s,Math.sqrt(ampSquaredSeconds/dt),dt,true);
        double melt=s.profile().material==CableProfile.Material.ALUMINIUM?660.3:1084.6;
        if(t<melt)return regular;
        return new State(s.profile(),s.length(),t,s.capacity(),s.cooling(),s.ambient(),s.threshold(),
            s.limit(),s.limit(),CableInsulationState.failedAfterHeating(s.profile(),s.insulationFailed(),t),true,s.paidItems());
    }
    public static State advance(State s,double amps,double dt,boolean enabled){
        if(!enabled||s.conductorFailed()||!Double.isFinite(amps)||!Double.isFinite(dt)||dt<=0)return s;
        double energy=(amps*amps*s.resistance()-s.cooling()*(s.temperature()-s.ambient()))*dt;
        if(!Double.isFinite(energy))return s;
        double t=s.temperature()+energy/s.capacity();
        if(!Double.isFinite(t))return s;
        int ticks=s.overheatTicks();
        if(t>s.threshold()&&energy>0)ticks=Math.min(s.limit(),ticks+1);
        else if(energy<=0){ticks=0;t=Math.min(t,s.threshold()+10);}
        boolean insulation=CableInsulationState.failedAfterHeating(s.profile(),s.insulationFailed(),t);
        return new State(s.profile(),s.length(),t,s.capacity(),s.cooling(),s.ambient(),s.threshold(),
            ticks,s.limit(),insulation,ticks>=s.limit(),s.paidItems());
    }
}
