package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Finite-buffer averaged conversion equations, no semiconductor switching claim. */
public final class IndustrialConversion {
    private IndustrialConversion(){}
    public static double peak(double lineRms,double bus,int phases){return Math.max(0,Math.min(lineRms*Math.sqrt(2)/(phases==3?Math.sqrt(3):1),bus*(phases==3?1/Math.sqrt(3):1)));}
    public static double outputLimit(double energy,double efficiency,double dt,double peak,int phases,double amps,double watts){
        if(peak<=.01||dt<=0||energy<=0)return 0;
        double denominator=phases*peak;
        return Math.max(0,Math.min(Math.min(amps*Math.sqrt(2),watts/denominator),energy*efficiency/(dt*denominator)));
    }
    public static double capacity(double watts){return watts*.2;}
}
