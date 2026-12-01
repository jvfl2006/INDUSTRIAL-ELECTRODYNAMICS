package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Calibrated game dimensions; linear core, fixed copper cross-section, positive winding resistance. */
public record TransformerDesign(int primaryTurns,int secondaryTurns,double area,double path,double meanTurn,double copperArea) {
    public TransformerDesign{
        if(primaryTurns<1||secondaryTurns<1||primaryTurns>6400||secondaryTurns>6400||area<=0||path<=0||meanTurn<=0||copperArea<=0)throw new IllegalArgumentException("Invalid transformer design");
    }
    public double ratio(){return (double)secondaryTurns/primaryTurns;}
    public double magnetizing(){return 4*Math.PI*1e-7*1200*area/path*primaryTurns*primaryTurns;}
    public double primaryR(){return 1.72e-8*meanTurn*primaryTurns/copperArea;}
    public double secondaryR(){return 1.72e-8*meanTurn*secondaryTurns/copperArea;}
    public double primaryLeakage(){return Math.max(1e-6,magnetizing()*.005);}
    public double secondaryLeakage(){return Math.max(1e-6,magnetizing()*ratio()*ratio()*.005);}
    public double peakFluxDensity(double volts,double hz){return hz>0?Math.abs(volts)/(4.44*hz*primaryTurns*area):Double.NaN;}
    public static TransformerDesign compact(int p,int s){return new TransformerDesign(p,s,.0015,.35,.18,2.5e-6);}
    public static TransformerDesign modular(int p,int s,int perimeter){return new TransformerDesign(p,s,.004,.12*perimeter,.4,6e-6);}
}
