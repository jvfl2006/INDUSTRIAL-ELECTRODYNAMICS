package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Three balanced phase-to-floating-star shunt legs. Nominal var, not ideal Q injection. */
public final class ReactiveBankSizing {
    private ReactiveBankSizing(){}
    public static double capacitance(double lineV,double hz,double var){return var/(2*Math.PI*hz*lineV*lineV);}
    public static double inductance(double lineV,double hz,double var){return lineV*lineV/(2*Math.PI*hz*var);}
}
