package io.github.jvfl2006.industrialelectrodynamics.api;

import java.util.Objects;
import java.util.Optional;

/**
 * Internal IED API, experimental internal revision. Pure Java contract.
 * Read on the owning server thread. Never loads chunks, binds circuits,
 * advances the solver or modifies saved state. A location is a lookup
 * address, NOT a persistent component identity.
 */
public interface ElectricalReadAccess {
    String REVISION = "0.3";
    record Location(String dimension, int x, int y, int z) {
        public Location {
            Objects.requireNonNull(dimension);
            if (dimension.isBlank()) throw new IllegalArgumentException("dimension");
        }
    }
    enum Residency {
        LOADED, DETACHED_CONNECTED, DETACHED_PENDING, CATALOG_ONLY, UNAVAILABLE
    }
    /** Existing, completed, time-weighted measurement window; not a new solve.
     * Current and active power for a source are positive when delivered.
     */
    record Measurement(double seconds, double meanVolts, double meanAmps,
                       double rmsVolts, double rmsAmps, double activeWatts,
                       double apparentVA, double energyJoules, double powerFactor) {}
    /** Nominal settings and observed values are deliberately distinct.
     * An absent measurement must not be treated as zero voltage.
     * solvedSamples is a model-local counter, not a persistent total.
     */
    record SourceSnapshot(boolean enabled, boolean tripped, String operatingState,
                          double dcVolts, double acRmsVolts, double frequencyHz,
                          double phaseDegrees, double resistanceOhms, double peakTripAmps,
                          double stepSeconds, long solvedSamples,
                          double deliveredJoules, double internalLossJoules,
                          Optional<Measurement> measurement) {
        public SourceSnapshot {
            Objects.requireNonNull(operatingState);
            Objects.requireNonNull(measurement);
        }
    }
    record SourceObservation(Residency residency, Optional<SourceSnapshot> snapshot) {
        public SourceObservation {
            Objects.requireNonNull(residency);
            Objects.requireNonNull(snapshot);
            boolean live = residency == Residency.LOADED || residency == Residency.DETACHED_CONNECTED
                || residency == Residency.DETACHED_PENDING;
            if (live != snapshot.isPresent()) throw new IllegalArgumentException("inconsistent source observation");
        }
        public static SourceObservation unavailable() {
            return new SourceObservation(Residency.UNAVAILABLE, Optional.empty());
        }
    }
    SourceObservation source(Location location);
}
