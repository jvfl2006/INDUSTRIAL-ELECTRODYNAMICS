package io.github.jvfl2006.industrialelectrodynamics;

// Embedded backend port of PersistentSourceCoupling; physics and callbacks unchanged.

import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ProvidedVoltageSourceCoupling;

/** Same native Power Grid MNA coupling for loaded and future detached source models.
 * Holds no block entity, Level, or terrain reference.
 */
final class EmbeddedPersistentSourceCoupling extends ProvidedVoltageSourceCoupling {
    private final PersistentSourceModel model;
    private PersistentSourceModel.Step pending;

    EmbeddedPersistentSourceCoupling(PersistentSourceModel model, IElectricNode positive, IElectricNode negative) {
        super(positive, negative, 0.01f);
        this.model = model;
    }
    @Override public void preSolve() {
        var step = model.begin(getNetwork() == null ? 0 : getNetwork().getDeltaTime());
        pending = step;
        if (getPreciseResistance() != step.resistance()) setResistance(step.resistance());
        setVoltage(step.voltage());
    }
    @Override public void postUpperSolve() {
        var step = pending; pending = null;
        boolean converged = getNetwork() != null && getNetwork().isConverged();
        if (!converged || step == null || !step.energized()) {
            model.finish(step, false, 0, 0); return;
        }
        // Power Grid coupling current enters its positive terminal.
        model.finish(step, true, getPositive().getVoltage() - getNegative().getVoltage(), -getCurrent());
    }
}
