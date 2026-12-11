package io.github.jvfl2006.industrialelectrodynamics.physics;

/** SI friction-clutch ratings. Thermal parameters are provisional gameplay
 * engineering estimates, not a certification of actual hardware. */
public enum IndustrialClutch {
    STANDARD(5000,60,500_000,180,250),
    HEAVY(500_000,4860,20_000_000,600,350);
    public final double torqueNm,inertia,heatCapacity,coolingSeconds,tripC;
    IndustrialClutch(double t,double j,double c,double cooling,double trip){
        torqueNm=t;inertia=j;heatCapacity=c;coolingSeconds=cooling;tripC=trip;
    }
    public double capacity(int redstone,boolean tripped){
        return tripped?0:torqueNm*(15-Math.max(0,Math.min(15,redstone)))/15;
    }
    public double transmittedLimit(int redstone,boolean tripped,double available){
        if(!Double.isFinite(available)||available<0)return 0;
        return Math.min(capacity(redstone,tripped),available);
    }
    /** Source work minus rotor work, using the rotor midpoint speed. */
    public static double slipWork(double signedTorque,double sourceOmega,double rotorStart,double rotorEnd,double dt){
        double work=signedTorque*(sourceOmega-(rotorStart+rotorEnd)*.5)*dt;
        if(!Double.isFinite(work))throw new ArithmeticException("nonfinite clutch work");
        return Math.max(0,work);
    }
    public double cool(double c,double dt){return 25+(c-25)*Math.exp(-dt/coolingSeconds);}
    public double heat(double c,double joules){return c+Math.max(0,joules)/heatCapacity;}
}
