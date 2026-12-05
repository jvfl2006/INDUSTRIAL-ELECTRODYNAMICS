package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook;
final class EmbeddedTeslaInputWire extends EmbeddedMonitoredResistance implements IOuterHook {
    private final TeslaInputModel model;
    EmbeddedTeslaInputWire(IElectricNode a,IElectricNode b,TeslaController controller){this(a,b,new TeslaInputModel(controller));}
    EmbeddedTeslaInputWire(IElectricNode a,IElectricNode b,TeslaInputModel model){super(GridProtection.OPEN_R,a,b);this.model=model;}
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
