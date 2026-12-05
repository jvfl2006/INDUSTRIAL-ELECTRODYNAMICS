package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
final class ArcChannelWire extends MonitoredResistance implements IOuterHook {
    final ArcChannelModel model;
    ArcChannelWire(IElectricNode a,IElectricNode b,ArcPhysics.Gap gap){super(GridProtection.OPEN_R,a,b);model=new ArcChannelModel(gap);}
    void gap(ArcPhysics.Gap next){model.gap(next);}
    void initialVoltage(double v){model.initialVoltage(v);}
    void returnResistance(double r){model.returnResistance(r);}
    boolean live(){return model.live();}
    double drainJ(){return model.drainJ();}
    double drainReturnJ(){return model.drainReturnJ();}
    @Override public void preSolve(){double r=model.prepare(potentialDifference());if(r!=getResistance())setResistance(r);}
    @Override public void postUpperSolve(){if(getNetwork()!=null&&isConverged())model.sample(potentialDifference(),current(),getNetwork().getDeltaTime());}
}
