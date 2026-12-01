package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Game-scale thermal fuse. Normalized temperature rise obeys a first-order
 * Joule-heating/cooling model. Melt is irreversible until physical replacement.
 * Not a manufacturer time-current curve or a real-world safety specification.
 */
public final class ThermalFuse {
    private ThermalFuse(){}
    public static final double TAU_SECONDS=2, MELT=1.44;
    public record Step(double heat,boolean blown){}
    public static Step advance(double heat,boolean blown,double amps,double rating,double dt){
        if(!Double.isFinite(heat)||heat<0||!Double.isFinite(amps)||!Double.isFinite(rating)||rating<=0
            ||!Double.isFinite(dt)||dt<=0)throw new IllegalArgumentException("Invalid thermal sample");
        if(blown)return new Step(Math.max(0,heat*Math.exp(-dt/TAU_SECONDS)),true);
        double ratio=Math.min(1e6,Math.abs(amps)/rating);
        double next=heat+(ratio*ratio-heat)*(-Math.expm1(-dt/TAU_SECONDS));
        return new Step(Math.min(MELT,Math.max(0,next)),next>=MELT);
    }
}
