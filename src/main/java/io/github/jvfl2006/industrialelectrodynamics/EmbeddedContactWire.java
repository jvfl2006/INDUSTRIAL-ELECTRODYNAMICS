package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
final class EmbeddedContactWire extends EmbeddedMonitoredResistance implements IOuterHook {
    final ContactEnergyModel model=new ContactEnergyModel();
    EmbeddedContactWire(IElectricNode a,IElectricNode b,double r){super(r,a,b);}
    @Override public void postUpperSolve(){if(getNetwork()!=null&&isConverged())model.sample(potentialDifference(),current(),getNetwork().getDeltaTime());}
}
