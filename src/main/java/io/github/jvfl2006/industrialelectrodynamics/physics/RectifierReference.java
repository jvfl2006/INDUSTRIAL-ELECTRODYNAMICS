package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Independent DC-side reference for 2/3-wire bridges with stiff AC input
 * and a resistive load. This is a test oracle, NOT the game circuit solver.
 * Ideal reverse blocking, finite forward drop/resistance. Multiple diodes
 * can conduct simultaneously near commutation. No smoothing capacitor.
 */
public final class RectifierReference {
    private RectifierReference(){}
    public record Sample(double positiveRail,double negativeRail,double loadAmps,
                         double inputWatts,double loadWatts,double diodeWatts) {
        public double dcVolts(){return positiveRail-negativeRail;}
    }
    private static double rail(double[] v,PowerDiode diode,double amps,boolean positive) {
        double extreme=positive?Double.NEGATIVE_INFINITY:Double.POSITIVE_INFINITY;
        for(double x:v)extreme=positive?Math.max(extreme,x):Math.min(extreme,x);
        double edge=extreme+(positive?-1:1)*diode.forwardDrop();
        double lo=positive?edge-amps*diode.onResistance():edge;
        double hi=positive?edge:edge+amps*diode.onResistance();
        for(int k=0;k<64;k++){
            double mid=(lo+hi)/2, sum=0;
            for(double x:v)sum+=diode.current(positive?x-mid:mid-x);
            if(positive?(sum>amps):(sum<amps))lo=mid;else hi=mid;
        }
        return (lo+hi)/2;
    }
    public static Sample solve(PowerDiode diode,double loadOhms,double... phaseVolts) {
        if(diode==null||diode.offConductance()!=0||!Double.isFinite(loadOhms)||loadOhms<=0
            ||phaseVolts==null||(phaseVolts.length!=2&&phaseVolts.length!=3))
            throw new IllegalArgumentException("Invalid bridge reference");
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(double v:phaseVolts){
            if(!Double.isFinite(v))throw new IllegalArgumentException("Invalid phase");
            min=Math.min(min,v);max=Math.max(max,v);
        }
        double span=max-min-2*diode.forwardDrop();
        if(span<=0){double common=min+(max-min)/2;return new Sample(common,common,0,0,0,0);}
        double lo=0,hi=span/loadOhms;
        for(int k=0;k<64;k++){
            double i=(lo+hi)/2;
            double p=rail(phaseVolts,diode,i,true),n=rail(phaseVolts,diode,i,false);
            if(p-n>i*loadOhms)lo=i;else hi=i;
        }
        double i=(lo+hi)/2,p=rail(phaseVolts,diode,i,true),n=rail(phaseVolts,diode,i,false);
        double input=0,loss=0;
        for(double v:phaseVolts){
            double top=diode.current(v-p),bottom=diode.current(n-v);
            input+=(v-min)*(top-bottom);
            loss+=diode.watts(v-p)+diode.watts(n-v);
        }
        return new Sample(p,n,i,input,i*i*loadOhms,loss);
    }
}
