package io.github.jvfl2006.industrialelectrodynamics;

// Embedded backend port of PowerDiodeWire; physics and callbacks unchanged.

import io.github.jvfl2006.industrialelectrodynamics.physics.PowerDiode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.AbstractElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook;

/** Passive nonlinear branch. Stamps a fresh tangent during each Newton iteration,
 * not a delayed game-tick switch. No independent energy source is introduced.
 */
final class EmbeddedPowerDiodeWire extends AbstractElectricWire implements ISolverHook {
    private final PowerDiode model;
    private final PowerDiode.Tangent conducting,blocking;
    private boolean reversed;
    private double g, intercept;
    EmbeddedPowerDiodeWire(PowerDiode model,IElectricNode anode,IElectricNode cathode) {
        super(anode,cathode);
        if(model==null||model.offConductance()<1e-8||anode==null||cathode==null||anode==cathode)
            throw new IllegalArgumentException("Diode requires distinct nodes and finite reverse conductance");
        this.model=model;g=model.offConductance();
        conducting=new PowerDiode.Tangent(model.offConductance()+1/model.onResistance(),-model.forwardDrop()/model.onResistance());
        blocking=new PowerDiode.Tangent(model.offConductance(),0);
    }
    @Override public double conductance(){return g;}
    @Override public double current(){
        if(network==null)return 0;
        double v=potentialDifference(),sign=reversed?-1:1;
        return Double.isFinite(v)?sign*model.current(sign*v):0;
    }
    @Override public boolean reversibleTrialStamps(){return true;}
    @Override public void startIteration(int iteration) {
        if(network==null)return;
        double sign=reversed?-1:1,v=sign*potentialDifference();
        if(!Double.isFinite(v))return;
        var tangent=v>model.forwardDrop()?conducting:blocking;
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
