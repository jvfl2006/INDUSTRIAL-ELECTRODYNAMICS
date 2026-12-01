package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.SurgeClamp;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.*;

/** Real passive symmetric nonlinear shunt using the same MNA stamp as the bridge diodes. */
class SurgeClampWire extends AbstractElectricWire implements ISolverHook {
    private final SurgeClamp clamp;
    private double g,intercept;
    SurgeClampWire(SurgeClamp model,IElectricNode a,IElectricNode b){super(a,b);clamp=model;g=model.leakage();}
    protected boolean failed(){return false;}
    @Override public double conductance(){return g;}
    @Override public double current(){if(network==null)return 0;double v=potentialDifference();return Double.isFinite(v)?clamp.current(v,failed()):0;}
    @Override public void startIteration(int iteration){
        if(network==null)return;double v=potentialDifference();if(!Double.isFinite(v))return;
        var t=clamp.tangent(v,failed());double old=g;g=t.conductance();intercept=t.intercept();
        if(g!=old)network.updateConductance(this,g-old);
    }
    @Override public void addResidual(IResidualAdder r){if(node1.getIndex()>=0)r.add(node1.getIndex(),intercept);if(node2.getIndex()>=0)r.add(node2.getIndex(),-intercept);}
    @Override public void flipNodes(){super.flipNodes();intercept=-intercept;}
}
