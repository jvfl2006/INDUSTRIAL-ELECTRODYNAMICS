package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Measurements derived from test excitation, not device configuration. */
public final class DM300ProbeMath {
    private DM300ProbeMath(){}
    public record Impedance(double resistance,double reactance){}
    public static double resistance(double volts,double amps){
        if(!Double.isFinite(volts)||!Double.isFinite(amps)||amps<=1e-12||volts<-.0001)return Double.NaN;
        return Math.max(0,volts/amps);
    }
    public static Impedance impedance(double vr,double vi,double ir,double ii){
        double den=ir*ir+ii*ii;
        if(!Double.isFinite(den)||den<1e-20)return new Impedance(Double.NaN,Double.NaN);
        return new Impedance((vr*ir+vi*ii)/den,(vi*ir-vr*ii)/den);
    }
    public static double capacitance(double reactance,double hz){
        return Double.isFinite(reactance)&&reactance< -1e-5&&Double.isFinite(hz)&&hz>0?-1/(2*Math.PI*hz*reactance):Double.NaN;
    }
    public static double inductance(double reactance,double hz){
        return Double.isFinite(reactance)&&reactance>1e-5&&Double.isFinite(hz)&&hz>0?reactance/(2*Math.PI*hz):Double.NaN;
    }
}
