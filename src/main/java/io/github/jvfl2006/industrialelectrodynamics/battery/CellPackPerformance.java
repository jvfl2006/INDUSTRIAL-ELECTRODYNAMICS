package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Chemistry-dependent equivalent DC resistance and accessible-charge estimate.
 * Coefficients are phenomenological estimates, not guaranteed cell characteristics.
 * Temperature affects accessible terminal charge through voltage sag, not an
 * artificial deletion of chemical energy when the battery becomes cold. */
public final class CellPackPerformance {
    private CellPackPerformance(){}
    private record ResistanceShape(double emptyGain,double emptyExponent,double coldExponent,double wearGain){}
    private static final ResistanceShape[] SHAPES=new ResistanceShape[BatteryChemistry.values().length];
    static{
        SHAPES[BatteryChemistry.LI_ION.ordinal()]=new ResistanceShape(1.4,4,.058,2);
        SHAPES[BatteryChemistry.NMC.ordinal()]=new ResistanceShape(2.2,4,.048,2.4);
        SHAPES[BatteryChemistry.LFP.ordinal()]=new ResistanceShape(1.3,6,.032,1.7);
        SHAPES[BatteryChemistry.LTO.ordinal()]=new ResistanceShape(.65,3,.016,1.2);
        SHAPES[BatteryChemistry.NICD.ordinal()]=new ResistanceShape(.8,2.5,Math.log(1.4)/25,1.5);
        SHAPES[BatteryChemistry.NIMH.ordinal()]=new ResistanceShape(2,3,.035,2);
        SHAPES[BatteryChemistry.SODIUM_ION.ordinal()]=new ResistanceShape(1.4,4,.024,1.8);
    }
    // Fitted gameplay near-empty knee; capacity/cutoff anchors from Samsung v0.2 §7.5–7.6.
    // Not a measured relaxed OCV table. Retain the original reference-pack table unchanged.
    private static final double[] LI_SOC={0,.01,.03,.05,.1,.2,.3,.4,.5,.6,.7,.8,.9,1};
    private static final double[] LI_V={0,2.60,2.80,3.14,3.45,3.55,3.62,3.68,3.74,3.81,3.88,3.98,4.08,4.2};
    static double lithiumVoltage(double soc){
        double s=Math.max(0,Math.min(1,soc));
        for(int j=1;j<LI_SOC.length;j++)if(s<=LI_SOC[j])return LI_V[j-1]+(LI_V[j]-LI_V[j-1])*(s-LI_SOC[j-1])/(LI_SOC[j]-LI_SOC[j-1]);
        return LI_V[LI_V.length-1];
    }
    static double lithiumIntegral(double soc){
        double s=Math.max(0,Math.min(1,soc)),sum=0;
        for(int j=1;j<LI_SOC.length;j++){double w=Math.max(0,Math.min(s,LI_SOC[j])-LI_SOC[j-1]),slope=(LI_V[j]-LI_V[j-1])/(LI_SOC[j]-LI_SOC[j-1]);sum+=w*(LI_V[j-1]+.5*slope*w);if(s<=LI_SOC[j])break;}
        return sum;
    }
    static double lithiumMaxSlope(){double max=0;for(int j=1;j<LI_SOC.length;j++)max=Math.max(max,(LI_V[j]-LI_V[j-1])/(LI_SOC[j]-LI_SOC[j-1]));return max;}
    public static double resistance(BatteryChemistry c,double r0,double soc,double temp,double soh){
        double empty=1-Math.max(0,Math.min(1,soc));
        var coeff=SHAPES[c.ordinal()];if(coeff==null)throw new IllegalArgumentException("Not a manufactured-cell profile");
        double charge=1+coeff.emptyGain*Math.pow(empty,coeff.emptyExponent);
        double cold=Math.exp(Math.min(4,Math.max(0,25-temp)*coeff.coldExponent));
        return r0*charge*cold*(1+coeff.wearGain*(1-Math.max(.05,Math.min(1,soh))));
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
