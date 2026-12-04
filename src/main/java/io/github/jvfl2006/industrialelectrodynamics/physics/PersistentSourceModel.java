package io.github.jvfl2006.industrialelectrodynamics.physics;

import java.util.Objects;

/** Electrical state, independent of a block entity, level or chunk. One solver owner at a time. */
public final class PersistentSourceModel {
    public record Snapshot(SourceSettings settings, boolean tripped, double angle,
                           double deliveredJ, double internalLossJ) {
        public Snapshot {
            Objects.requireNonNull(settings);
            if (!Double.isFinite(angle) || Math.abs(angle) > Math.PI + 1e-9 ||
                !Double.isFinite(deliveredJ) || !Double.isFinite(internalLossJ) || internalLossJ < 0)
                throw new IllegalArgumentException("Invalid source state");
        }
    }
    public record Step(double dt, double voltage, float resistance, boolean energized) {}
    private SourceSettings settings = SourceSettings.DEFAULT;
    private boolean tripped;
    private double angle, deliveredJ, internalLossJ, actualStep;
    private Step pending;
    private String state = "OFF";
    private MeasurementWindow window = new MeasurementWindow();
    private double elapsed;
    private long solvedSamples;
    private MeasurementWindow.Reading reading;

    public synchronized void configure(SourceSettings next) {
        settings = Objects.requireNonNull(next); tripped = false;
        angle = Math.toRadians(next.phaseDegrees()); pending = null;
        state = next.enabled() ? "PENDING" : "OFF"; resetMeasurements();
    }
    public synchronized Snapshot snapshot() { return new Snapshot(settings, tripped, angle, deliveredJ, internalLossJ); }
    public synchronized void restore(Snapshot s) {
        Objects.requireNonNull(s); settings = s.settings(); tripped = s.tripped(); angle = s.angle();
        deliveredJ = s.deliveredJ(); internalLossJ = s.internalLossJ(); pending = null; actualStep = 0;
        state = tripped ? "TRIPPED" : settings.enabled() ? "PENDING" : "OFF"; resetMeasurements();
    }
    public synchronized SourceSettings settings() { return settings; }
    public synchronized boolean tripped() { return tripped; }
    public synchronized String state() { return state; }
    public synchronized double actualStep() { return actualStep; }
    public synchronized MeasurementWindow.Reading reading() { return reading; }
    public synchronized long solvedSamples() { return solvedSamples; }
    public synchronized void invalidateReading() { reading = null; }
    private void resetMeasurements() { reading = null; elapsed = 0; window = new MeasurementWindow(); }

    /** Called once per existing solver substep, not per world tick. */
    public synchronized Step begin(double dt) {
        actualStep = Double.isFinite(dt) && dt > 0 ? dt : 0;
        boolean on = settings.enabled() && !tripped && settings.adequateStep(dt);
        state = tripped ? "TRIPPED" : !settings.enabled() ? "OFF" : on ? "ON" : "LOW_SAMPLE_RATE";
        float r = on ? (float)settings.resistance() : 1.0e6f;
        var step = new Step(actualStep, on ? settings.emf(angle) : 0, r, on);
        if (actualStep > 0) angle = Math.IEEEremainder(angle + 2 * Math.PI * settings.hz() * actualStep, 2 * Math.PI);
        if (!on) resetMeasurements();
        return pending = step;
    }
    /** Accept only the matching pending substep; stale/double callbacks cannot duplicate energy. */
    public synchronized boolean finish(Step step, boolean converged, double v, double deliveredCurrent) {
        if (step == null || pending != step) return false;
        pending = null;
        if (!step.energized() || !converged) { resetMeasurements(); return false; }
        double nextEnergy = deliveredJ + v * deliveredCurrent * step.dt();
        double nextLoss = internalLossJ + deliveredCurrent * deliveredCurrent * step.resistance() * step.dt();
        if (!Double.isFinite(v) || !Double.isFinite(deliveredCurrent) || !Double.isFinite(nextEnergy) || !Double.isFinite(nextLoss)) {
            tripped = true; state = "TRIPPED"; resetMeasurements(); return false;
        }
        deliveredJ = nextEnergy; internalLossJ = nextLoss; solvedSamples++;
        if (Math.abs(deliveredCurrent) > settings.tripAmps()) {
            tripped = true; state = "TRIPPED"; resetMeasurements(); return true;
        }
        window.add(v, deliveredCurrent, step.dt()); elapsed += step.dt();
        if (elapsed >= 1 - 1e-9) { reading = window.reading(); elapsed = 0; window = new MeasurementWindow(); }
        return true;
    }
}
