package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Nominal Thevenin source. Limit is a peak-current trip threshold, not a current regulator. */
public record SourceSettings(boolean enabled, double dc, double rms, double hz, double phaseDegrees,
                             double resistance, double tripAmps) {
    public static final SourceSettings DEFAULT = new SourceSettings(false, 24, 0, 0, 0, 0.01, 100);
    public SourceSettings {
        if (!Double.isFinite(dc) || Math.abs(dc) > 1000000 || !Double.isFinite(rms) || rms < 0 || rms > 1000000
                || !Double.isFinite(hz) || hz < 0 || hz > 120 || (rms > 0 && hz <= 0)
                || !Double.isFinite(phaseDegrees) || Math.abs(phaseDegrees) > 180
                || !Double.isFinite(resistance) || resistance < 0.001 || resistance > 1000
                || !Double.isFinite(tripAmps) || tripAmps < 0.01 || tripAmps > 10000)
            throw new IllegalArgumentException("Invalid source settings");
    }
    public SourceSettings withEnabled(boolean on) { return new SourceSettings(on, dc, rms, hz, phaseDegrees, resistance, tripAmps); }
    public boolean adequateStep(double dt) { return dt > 0 && (rms == 0 || hz * dt <= 0.050000001); }
    public double emf(double electricalAngle) { return dc + Math.sqrt(2) * rms * Math.sin(electricalAngle); }
}
