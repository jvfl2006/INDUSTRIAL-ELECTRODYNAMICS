package io.github.jvfl2006.industrialelectrodynamics.mechanics;
import net.minecraft.core.Direction;
/** Optional external and native prime movers/loads share only this SI interface. */
public interface MechanicalEndpoint {
    record Drive(double rpm,double torqueLimitNm) {
        public static final Drive OFF=new Drive(0,0);
    }
    boolean accepts(Direction face);
    /** Observer only: must not reserve stress, switch modes or advance mechanics. */
    default String diagnostic(){return getClass().getSimpleName();}
    default Drive drive(){return Drive.OFF;}
    default void draw(double torqueNm,double rpm){}
    default double load(double rpm,double maxTorqueNm){return 0;}
    default void delivered(double torqueNm,double rpm){}
    /** Positive only for a receptive finite-inertia shaft, unlike a fixed speed source. */
    default double coupledInertia(){return 0;}
    /** Read coupled RPM even after this tick has consumed its torque allowance. */
    default double coupledRpm(){return drive().rpm();}
    /** Signed reaction impulse, positive generator torque extracts energy from this shaft. */
    default void coupledTorque(double generatorTorqueNm,double sourceRpm,double dt){}

}
