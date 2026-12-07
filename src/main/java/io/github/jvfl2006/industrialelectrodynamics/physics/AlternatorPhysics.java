package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Averaged winding equivalent. Effective field is inherited from the original
 * DC machine; no new excitation winding blocks or artificial voltage gain. */
public final class AlternatorPhysics {
    private AlternatorPhysics(){}
    public static boolean validPoles(int n){return n==2||n==4||n==6||n==8||n==12;}
    public static double omega(double rpm){return rpm*Math.PI/30;}
    public static double hz(double rpm,int poles){if(!validPoles(poles))throw new IllegalArgumentException("Poles");return Math.abs(rpm)*poles/120;}
    public static double advance(double angle,double rpm,int poles,double dt){return Math.IEEEremainder(angle+omega(rpm)*poles*.5*dt,2*Math.PI);}
    public static double coefficient(double field,int phases,int phase,double angle){return Math.sqrt(2)*field/phases*Math.sin(angle-phase*2*Math.PI/3);}
    /** Positive current is absorbed at the winding positive terminal. */
    public record Work(double shaftJ,double outputJ,double heatJ,double torque){}
    public static Work work(double k,double rpm,double current,double resistance,double dt){
        double e=k*omega(rpm),v=e+resistance*current;
        return new Work(-e*current*dt,-v*current*dt,current*current*resistance*dt,k*current);
    }
}
