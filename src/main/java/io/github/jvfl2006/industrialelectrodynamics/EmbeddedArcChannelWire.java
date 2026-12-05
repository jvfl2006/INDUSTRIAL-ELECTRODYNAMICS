package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook;
final class EmbeddedArcChannelWire extends EmbeddedMonitoredResistance implements IOuterHook {
    final ArcChannelModel model;
    EmbeddedArcChannelWire(IElectricNode a,IElectricNode b,ArcPhysics.Gap gap){super(GridProtection.OPEN_R,a,b);model=new ArcChannelModel(gap);}
    void gap(ArcPhysics.Gap next){model.gap(next);}
    void initialVoltage(double v){model.initialVoltage(v);}
    void returnResistance(double r){model.returnResistance(r);}
    boolean live(){return model.live();}
    double drainJ(){return model.drainJ();}
    double drainReturnJ(){return model.drainReturnJ();}
    @Override public void preSolve(){double r=model.prepare(potentialDifference());if(r!=getResistance())setResistance(r);}
    @Override public void postUpperSolve(){if(getNetwork()!=null&&isConverged())model.sample(potentialDifference(),current(),getNetwork().getDeltaTime());}
}
