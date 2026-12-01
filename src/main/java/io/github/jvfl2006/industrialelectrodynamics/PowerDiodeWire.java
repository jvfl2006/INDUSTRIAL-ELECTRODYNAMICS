package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.PowerDiode;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IResidualAdder;
import org.patryk3211.powergrid.electricity.sim.solver.ISolverHook;

/** Passive nonlinear branch. Stamps a fresh tangent during each Newton iteration,
 * not a delayed game-tick switch. No independent energy source is introduced.
 */
final class PowerDiodeWire extends AbstractElectricWire implements ISolverHook {
    private final PowerDiode model;
    private boolean reversed;
    private double g, intercept;
    PowerDiodeWire(PowerDiode model,IElectricNode anode,IElectricNode cathode) {
        super(anode,cathode);
        if(model==null||model.offConductance()<1e-8||anode==null||cathode==null||anode==cathode)
            throw new IllegalArgumentException("Diode requires distinct nodes and finite reverse conductance");
        this.model=model;g=model.offConductance();
    }
    @Override public double conductance(){return g;}
    @Override public double current(){
        if(network==null)return 0;
        double v=potentialDifference(),sign=reversed?-1:1;
        return Double.isFinite(v)?sign*model.current(sign*v):0;
    }
    @Override public void startIteration(int iteration) {
        if(network==null)return;
        double sign=reversed?-1:1,v=sign*potentialDifference();
        if(!Double.isFinite(v))return;
        var tangent=model.tangent(v);
        double old=g;
        g=tangent.conductance();
        intercept=sign*tangent.intercept();
        if(g!=old)network.updateConductance(this,g-old);
    }
    @Override public void addResidual(IResidualAdder residual) {
        if(node1.getIndex()>=0)residual.add(node1.getIndex(),intercept);
        if(node2.getIndex()>=0)residual.add(node2.getIndex(),-intercept);
    }
    @Override public void flipNodes(){
        super.flipNodes();reversed=!reversed;intercept=-intercept;
    }
}
