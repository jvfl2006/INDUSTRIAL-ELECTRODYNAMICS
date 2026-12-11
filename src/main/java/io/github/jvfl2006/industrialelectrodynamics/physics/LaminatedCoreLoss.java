package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Calibrated passive electrical-steel equivalent, not a measured material grade.
 * Reference loss at 50 Hz and 1.5 T: 0.8 W/kg hysteresis, 0.4 W/kg eddy current.
 * Hysteresis integrates along |dB| with exponent 1.6; eddy losses scale with (dB/dt)^2.
 * Smooth near zero voltage to keep a monotone, finite conductance. */
public record LaminatedCoreLoss(double massKg,double turnArea) {
    private static final double BREF=1.5,FREF=50,EXP=1.6;
    private static final double H=.8*EXP/(4*FREF*Math.pow(BREF,EXP));
    private static final double E=.8/Math.pow(2*Math.PI*FREF*BREF,2);
    public LaminatedCoreLoss{
        if(!Double.isFinite(massKg)||massKg<=0||!Double.isFinite(turnArea)||turnArea<=0)throw new IllegalArgumentException("invalid core loss geometry");
    }
    public double conductance(double fluxLinkage,double voltage){
        double b=Math.abs(fluxLinkage)/turnArea;
        double eddy=massKg*E/(turnArea*turnArea);
        double hysteresis=massKg*H*Math.pow(b,EXP-1)/turnArea;
        double epsilon=turnArea*2*Math.PI*FREF*BREF*.002;
        return eddy+hysteresis/Math.hypot(voltage,epsilon);
    }
    public double watts(double fluxLinkage,double voltage){return conductance(fluxLinkage,voltage)*voltage*voltage;}
}
