package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Chemistry-dependent equivalent DC resistance and accessible-charge estimate.
 * Coefficients are phenomenological estimates, not guaranteed cell characteristics.
 * Temperature affects accessible terminal charge through voltage sag, not an
 * artificial deletion of chemical energy when the battery becomes cold. */
public final class CellPackPerformance {
    private CellPackPerformance(){}
    public static double resistance(BatteryChemistry c,double r0,double soc,double temp,double soh){
        double empty=1-Math.max(0,Math.min(1,soc));
        double[] coeff=switch(c){
            case LI_ION -> new double[]{1.7,4,.043,2.0};
            case NMC -> new double[]{2.2,4,.048,2.4};
            case LFP -> new double[]{1.3,6,.032,1.7};
            case LTO -> new double[]{.65,3,.016,1.2};
            case NICD -> new double[]{.8,2.5,Math.log(1.4)/25,1.5};
            case NIMH -> new double[]{2.0,3,.035,2.0};
            case SODIUM_ION -> new double[]{1.4,4,.024,1.8};
            default -> throw new IllegalArgumentException("Not a manufactured-cell profile");
        };
        double charge=1+coeff[0]*Math.pow(empty,coeff[1]);
        double cold=Math.exp(Math.min(4,Math.max(0,25-temp)*coeff[2]));
        return r0*charge*cold*(1+coeff[3]*(1-Math.max(.05,Math.min(1,soh))));
    }
    /** Estimated constant-current capacity before voltage cutoff at fixed temperature.
     * This ignores self-heating/relaxation history; it is a reference curve, not SOC. */
    public static double accessibleFraction(BatteryProfile p,double current,double temp,double soh,double extraOhms){
        if(!Double.isFinite(current)||current<0||!Double.isFinite(temp)||!Double.isFinite(soh)||soh<.05||soh>1||!Double.isFinite(extraOhms)||extraOhms<0)
            throw new IllegalArgumentException("Invalid performance estimate");
        if(current==0)return 1;
        java.util.function.DoubleUnaryOperator v=s->p.voltage(s)-current*(p.resistance(s,temp,soh)+p.r1+extraOhms);
        if(v.applyAsDouble(1)<p.cutV)return 0;
        double lo=0,hi=1;
        for(int n=0;n<36;n++){double mid=(lo+hi)*.5;if(v.applyAsDouble(mid)<p.cutV)lo=mid;else hi=mid;}
        return 1-hi;
    }
}
