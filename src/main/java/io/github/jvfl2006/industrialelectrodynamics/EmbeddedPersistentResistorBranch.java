package io.github.jvfl2006.industrialelectrodynamics;

// Embedded backend port of PersistentResistorBranch; physics and callbacks unchanged.

import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentResistorModel;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook;

/** Native non-reduced resistor branch, independent of a block entity. */
final class EmbeddedPersistentResistorBranch extends EmbeddedMonitoredResistance implements IOuterHook {
    private final PersistentResistorModel model;
    private PersistentResistorModel.Step pending;
    EmbeddedPersistentResistorBranch(PersistentResistorModel model, IElectricNode a, IElectricNode b) {
        super(model.baseOhms(),a,b); this.model=model;
    }
    @Override public void preSolve() {
        pending=model.begin();
        if (getResistance()!=pending.resistance()) setResistance(pending.resistance());
    }
    @Override public void postUpperSolve() {
        var step=pending;pending=null;
        if(getNetwork()==null||!isConverged()) {model.finish(step,false,0,0,0);return;}
        model.finish(step,true,potentialDifference(),current(),getNetwork().getDeltaTime());
    }
}
