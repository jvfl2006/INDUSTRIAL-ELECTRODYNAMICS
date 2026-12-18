package io.github.jvfl2006.industrialelectrodynamics;

/** Virtual winding design for the game; the field is an abstract coupling
 * coefficient rather than a calibrated magnetic flux density. */
final class WindingCalibration {
    private WindingCalibration(){}
    static final double TURNS=120, MEAN_TURN_M=.8, AREA_MM2=.220672;
    static double coldResistance(double turns,double length,double area){
        double r=.01724*turns*length/area;
        if(!Double.isFinite(r)||r<.0001||r>1e6)throw new IllegalArgumentException("invalid winding geometry");
        return r;
    }
    static double inductance(double turns){return .075*Math.pow(turns/TURNS,2);}
    static double field(double amps,double turns){
        if(!Double.isFinite(amps))return 0;
        double x=amps*turns/TURNS;
        return .001+10*Math.tanh(.75*x)+2.5*Math.tanh(.1*x);
    }
    static double capacity(double turns,double length,double area){return Math.max(100,turns*length*area*.00896*385);}
    static double hotResistance(double cold,double temp){return cold*Math.max(.25,1+.00393*(temp-20));}
    static double nextTemperature(double temp,double watts,double dt,double capacity){
        double cooling=Math.max(2,.25*Math.sqrt(capacity));
        return Math.max(-50,Math.min(2000,temp+(20-temp+watts/cooling)*(-Math.expm1(-cooling*dt/capacity))));
    }
}
