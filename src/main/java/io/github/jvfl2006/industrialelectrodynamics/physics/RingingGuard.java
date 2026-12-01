package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Detect persistent near-Nyquist alternating increments, not ordinary 60 Hz AC.
 * Request a short backward-Euler interval; countdown advances only on solved samples.
 * No stored current or flux is cleared. */
public final class RingingGuard {
    private double previous=Double.NaN, difference;
    private int reversals, remaining;
    public boolean damping(){return remaining>0;}
    public void sample(double voltage){
        if(!Double.isFinite(voltage))return;
        if(remaining>0){
            remaining--; previous=voltage; difference=0; reversals=0; return;
        }
        double next=voltage-previous;
        if(Double.isFinite(next)&&Math.abs(next)>=.05&&Math.abs(difference)>=.05
            &&Math.signum(next)!=Math.signum(difference)
            &&Math.min(Math.abs(next),Math.abs(difference))>=.55*Math.max(Math.abs(next),Math.abs(difference))){
            if(++reversals>=4){remaining=8;reversals=0;}
        }else reversals=0;
        previous=voltage; difference=Double.isFinite(next)?next:0;
    }
    public static double inductorConductance(double l,double r,double dt){return 1/(r+l/dt);}
    public static double inductorHistory(double l,double r,double dt,double i){double k=l/dt;return k*i/(r+k);}
}
