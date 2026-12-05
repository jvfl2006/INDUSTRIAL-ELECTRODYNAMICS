package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
final class TeslaInputWire extends MonitoredResistance implements IOuterHook {
    private final TeslaInputModel model;
    TeslaInputWire(IElectricNode a,IElectricNode b,TeslaController controller){this(a,b,new TeslaInputModel(controller));}
    TeslaInputWire(IElectricNode a,IElectricNode b,TeslaInputModel model){super(GridProtection.OPEN_R,a,b);this.model=model;}
    void demandW(double w){model.demandW(w);}
    TeslaController.State state(){return model.state();}
    boolean takeSampled(){return model.takeSampled();}
    double drainDischargeJ(){return model.drain();}
    @Override public void preSolve(){
        if(getNetwork()==null)return;double r=model.prepare(getNetwork().getDeltaTime());if(r!=getResistance())setResistance(r);
    }
    @Override public void postUpperSolve(){
        if(getNetwork()!=null&&isConverged())model.sample(potentialDifference(),current(),getNetwork().getDeltaTime());
    }
}
