package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.VoltageSourceCoupling;

/** Explicit opt-in diagnostic only. Never attaches a circuit to a game world. */
public final class EmbeddedSolverProbe {
    private EmbeddedSolverProbe() {}

    public record Result(boolean converged, double voltage, double current,
                         double expectedVoltage, double expectedCurrent) {
        public boolean passed() {
            return converged && Double.isFinite(voltage) && Double.isFinite(current)
                && Math.abs(voltage - expectedVoltage) <= 1e-6
                && Math.abs(current - expectedCurrent) <= 1e-6;
        }
    }

    public static Result run() {
        var network = new ElectricalNetwork(true);
        try {
            var positive = new FloatingNode();
            var negative = new FloatingNode();
            network.addNodes(positive, negative);
            network.addNode(new VoltageSourceCoupling(positive, negative, .25f, 120));
            var load = new ElectricWire(10, positive, negative);
            network.addWire(load);
            for (int tick = 0; tick < 10; tick++) network.calculate(4);
            return new Result(network.isConverged(), load.potentialDifference(),
                load.current(), 120 / 1.025, 120 / 10.25);
        } finally {
            network.cleanup();
        }
    }
}
