package io.github.jvfl2006.industrialelectrodynamics.solverlab;

/** Native mathematical primitives for the Power Grid rheostat and carbon-pile regulator.
 * Adapted from RheostatBlockEntity and CarbonPileCoilBlockEntity (patryk3211, Apache-2.0).
 * No world or external-mod dependency. The world graph owns the eventual branches.
 */
public final class GeneratorRegulation {
    private GeneratorRegulation() {}
    public record Rheostat(double firstOhms, double secondOhms) {}
    public static Rheostat rheostat(double resistance, double arm) {
        if (!Double.isFinite(resistance) || resistance <= 0 || !Double.isFinite(arm))
            throw new IllegalArgumentException("Invalid rheostat state");
        double ratio = .01 + .98 * Math.max(0, Math.min(1, arm));
        return new Rheostat((1-ratio)*resistance, ratio*resistance);
    }
    public static double coilPull(double previous, double current) {
        if (!Double.isFinite(previous) || !Double.isFinite(current)) throw new IllegalArgumentException("Invalid coil state");
        return .5 * Math.max(0, Math.min(2, previous)) + .5 * Math.min(2, Math.abs(current)*5);
    }
    public static double pileResistance(double base, double trim, double pull, double gain) {
        if (!Double.isFinite(base) || base < 0 || !Double.isFinite(trim) || trim <= 0 ||
            !Double.isFinite(pull) || pull < 0 || !Double.isFinite(gain) || gain < 0)
            throw new IllegalArgumentException("Invalid carbon pile state");
        if (base == 0) return Double.POSITIVE_INFINITY; // open circuit, no carbon stack
        return base * trim * (1 + Math.pow(pull, 1.5) * gain);
    }
}
