package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.node.ProvidedVoltageSourceCoupling;

/** Same native Power Grid MNA coupling for loaded and future detached source models.
 * Holds no block entity, Level, or terrain reference.
 */
final class PersistentSourceCoupling extends ProvidedVoltageSourceCoupling {
    private final PersistentSourceModel model;
    private PersistentSourceModel.Step pending;

    PersistentSourceCoupling(PersistentSourceModel model, IElectricNode positive, IElectricNode negative) {
        super(positive, negative, 0.01f);
        this.model = model;
    }
    @Override public void preSolve() {
        var step = model.begin(getNetwork() == null ? 0 : getNetwork().getDeltaTime());
        pending = step;
        if (getResistance() != step.resistance()) setResistance(step.resistance());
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
