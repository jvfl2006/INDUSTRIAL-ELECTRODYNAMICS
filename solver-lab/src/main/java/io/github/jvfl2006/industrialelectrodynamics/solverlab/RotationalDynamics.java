package io.github.jvfl2006.industrialelectrodynamics.solverlab;

/** Independent SI rotational primitives. RPM is an I/O unit, never an integration unit. */
public final class RotationalDynamics {
    private RotationalDynamics() {}
    public static final double RAD_PER_RPM = Math.PI / 30.0;
    public static final double GAME_TICK_SECONDS = 0.05;

    public static double radiansPerSecond(double rpm) { return rpm * RAD_PER_RPM; }
    public static double rpm(double radiansPerSecond) { return radiansPerSecond / RAD_PER_RPM; }
    public static double power(double torqueNm, double omega) { return torqueNm * omega; }
    public static double kineticEnergy(double inertia, double omega) {
        requirePositive(inertia, "inertia");
        requireFinite(omega, "omega");
        return .5 * inertia * omega * omega;
    }
    public static void requireFinite(double value, String name) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException(name);
    }
    public static void requirePositive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0) throw new IllegalArgumentException(name);
    }
    public record Step(double omega, double angleDelta, double workJ) {}
    /** Constant net torque over dt; midpoint work is exactly the change in kinetic energy. */
    public static Step step(double omega, double inertia, double torque, double dt) {
        requirePositive(inertia, "inertia");
        requirePositive(dt, "dt");
        requireFinite(omega, "omega");
        requireFinite(torque, "torque");
        double next = omega + torque * dt / inertia;
        double angle = (omega + next) * .5 * dt;
        return new Step(next, angle, torque * angle);
    }
    /** Passive brake never reverses the shaft within the interval. */
    public static double brakeTorque(double omega, double inertia, double maximumNm, double dt) {
        requirePositive(inertia, "inertia");
        requirePositive(dt, "dt");
        requireFinite(omega, "omega");
        requireFinite(maximumNm, "maximum torque");
        if (maximumNm < 0) throw new IllegalArgumentException("negative brake");
        return -Math.copySign(Math.min(maximumNm, Math.abs(omega) * inertia / dt), omega);
    }
    /** Source-only friction clutch: no fictitious backfeeding into a non-receptive source. */
    public static double driveTorque(double sourceOmega, double rotorOmega, double inertia,
                                     double maximumNm, double dt) {
        requirePositive(inertia, "inertia");
        requirePositive(dt, "dt");
        requireFinite(sourceOmega, "source omega");
        requireFinite(rotorOmega, "rotor omega");
        requireFinite(maximumNm, "maximum torque");
        if (maximumNm < 0) throw new IllegalArgumentException("negative drive limit");
        if (sourceOmega == 0) return 0;
        double sign = Math.signum(sourceOmega);
        double slip = (sourceOmega - rotorOmega) * sign;
        return sign * Math.min(maximumNm, Math.max(0, slip * inertia / dt));
    }
}
