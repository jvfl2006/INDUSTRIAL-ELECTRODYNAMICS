package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import java.util.Optional;

/** Copy the existing model's readings without recalculation or callbacks. */
final class SourceObservationMapper {
    private SourceObservationMapper() {}
    static SourceObservation observe(PersistentSourceModel model, Residency residency) {
        synchronized (model) {
            var snapshot = model.snapshot();
            var s = snapshot.settings();
            var m = model.reading();
            var measurement = m == null ? Optional.<Measurement>empty()
                : Optional.of(new Measurement(m.seconds(), m.meanVolts(), m.meanAmps(),
                    m.rmsVolts(), m.rmsAmps(), m.activeWatts(), m.apparentVA(),
                    m.energyJoules(), m.powerFactor()));
            return new SourceObservation(residency, Optional.of(new SourceSnapshot(
                s.enabled(), snapshot.tripped(), model.state(), s.dc(), s.rms(), s.hz(),
                s.phaseDegrees(), s.resistance(), s.tripAmps(), model.actualStep(),
                model.solvedSamples(), snapshot.deliveredJ(), snapshot.internalLossJ(), measurement)));
        }
    }
}
