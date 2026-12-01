package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Simultaneous solver samples, independent of neutral reference and waveform shape. */
public final class ThreePhaseVoltageMeter {
    public record Reading(double ab, double bc, double ca) {}
    private double elapsed, ab2, bc2, ca2;
    public Reading add(double a,double b,double c,double dt) {
        if(!Double.isFinite(a)||!Double.isFinite(b)||!Double.isFinite(c)||!Double.isFinite(dt)||dt<=0)return null;
        double ab=a-b,bc=b-c,ca=c-a;
        ab2+=ab*ab*dt;bc2+=bc*bc*dt;ca2+=ca*ca*dt;elapsed+=dt;
        if(elapsed<1-1e-9)return null;
        var reading=new Reading(Math.sqrt(ab2/elapsed),Math.sqrt(bc2/elapsed),Math.sqrt(ca2/elapsed));
        elapsed=ab2=bc2=ca2=0;
        return reading;
    }
}
