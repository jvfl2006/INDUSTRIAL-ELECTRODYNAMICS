package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Time-weighted sample accumulator; signed power uses passive sign convention. */
public final class MeasurementWindow {
    private double duration, voltageIntegral, currentIntegral, voltageSquared, currentSquared, joules;
    public void add(double voltage, double current, double dtSeconds) {
        if (!Double.isFinite(voltage) || !Double.isFinite(current)
                || !Double.isFinite(dtSeconds) || dtSeconds <= 0)
            throw new IllegalArgumentException("Invalid sample");
        duration += dtSeconds;
        voltageIntegral += voltage * dtSeconds;
        currentIntegral += current * dtSeconds;
        voltageSquared += voltage * voltage * dtSeconds;
        currentSquared += current * current * dtSeconds;
        joules += voltage * current * dtSeconds;
    }
    public Reading reading() {
        if (duration == 0) throw new IllegalStateException("No samples");
        double vrms = Math.sqrt(voltageSquared / duration);
        double irms = Math.sqrt(currentSquared / duration);
        double active = joules / duration;
        double apparent = vrms * irms;
        return new Reading(duration, voltageIntegral / duration, currentIntegral / duration,
                vrms, irms, active, apparent, joules,
                apparent == 0 ? 0 : Math.max(-1, Math.min(1, active / apparent)));
    }
    public record Reading(double seconds, double meanVolts, double meanAmps,
                          double rmsVolts, double rmsAmps, double activeWatts,
                          double apparentVA, double energyJoules, double powerFactor) {}
}
