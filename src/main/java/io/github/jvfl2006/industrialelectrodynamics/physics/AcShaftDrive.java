package io.github.jvfl2006.industrialelectrodynamics.physics;

import java.util.List;

/** Immutable, resident-world shaft input and accepted substep work.
 * A source-only clutch cannot backfeed a Create network. SI inside the solver. */
public final class AcShaftDrive {
    private AcShaftDrive(){}
    public record Input(double sourceRpm,double targetRpm,double limitNm) {
        public Input {
            if(!Double.isFinite(sourceRpm)||!Double.isFinite(targetRpm)||!Double.isFinite(limitNm)||limitNm<0||
                Math.abs(sourceRpm)>30000||Math.abs(targetRpm)>30000||
                Math.abs(targetRpm)>Math.abs(sourceRpm)+1e-6||
                targetRpm!=0&&Math.signum(targetRpm)!=Math.signum(sourceRpm))
                throw new IllegalArgumentException("Invalid AC shaft drive");
        }
        public double sourceOmega(){return AlternatorPhysics.omega(sourceRpm);}
        public double targetOmega(){return AlternatorPhysics.omega(targetRpm);}
    }
    public record Work(double impulse,double sourceJ,double rotorJ,double slipJ) {
        public static final Work ZERO=new Work(0,0,0,0);
        public Work add(Work b){return new Work(impulse+b.impulse,sourceJ+b.sourceJ,rotorJ+b.rotorJ,slipJ+b.slipJ);}
        public double averageTorque(){return impulse/.05;}
    }
    public record Result(double endRpm,double reactionTorque,List<Work> drives,double frictionJ,double angleDelta) {
        public Result{drives=List.copyOf(drives);}
    }
    /** Monotone, bounded source-only clutch law. Implicit slip evaluation
     * supplies torque at synchronization without a discontinuous current cap. */
    public static double torque(Input input,double omega,double slope){
        double sign=Math.signum(input.targetRpm());
        return sign*Math.min(input.limitNm(),Math.max(0,slope*(input.targetOmega()-omega)*sign));
    }
    public static double brake(double omega,double maximum,double slope){
        return -Math.copySign(Math.min(maximum,slope*Math.abs(omega)),omega);
    }
    public static Work work(Input input,double omega,double slope,double dt){
        double impulse=torque(input,omega,slope)*dt;
        double source=impulse*input.sourceOmega(),rotor=impulse*omega;
        double slip=impulse*(input.sourceOmega()-omega);
        if(!Double.isFinite(source)||!Double.isFinite(rotor)||!Double.isFinite(slip)||slip< -1e-8)
            throw new ArithmeticException("Invalid clutch work");
        return new Work(impulse,source,rotor,Math.max(0,slip));
    }
}
