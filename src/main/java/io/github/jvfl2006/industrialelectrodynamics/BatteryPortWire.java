package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.BatteryPhysics;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.node.ITimeAwareWire;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
import org.patryk3211.powergrid.electricity.sim.solver.IStaticResidual;
import org.patryk3211.powergrid.electricity.sim.solver.IResidualAdder;

/** Bidirectional Norton companion; both terminals float. No independent earth reference. */
final class BatteryPortWire extends AbstractElectricWire implements ITimeAwareWire,IOuterHook,IStaticResidual {
    private final LabDeviceEntity owner;
    private LabDeviceEntity.BatteryPack pack;
    private BatteryPhysics.Step step;
    private double g=100,historyCurrent;
    private int orientation=1;
    BatteryPortWire(LabDeviceEntity owner,IElectricNode positive,IElectricNode negative){super(positive,negative);this.owner=owner;}
    @Override public boolean isSource(){return true;}
    @Override public double conductance(){return g;}
    private boolean active(){return network!=null&&(node1==null||(!network.isLeaf(node1)&&node1.getIndex()>=0))
        &&(node2==null||(!network.isLeaf(node2)&&node2.getIndex()>=0));}
    @Override public void preSolve(){
        if(pack!=null)owner.cancelBatteryStep(pack);
        double dt=getDeltaTime();
        if(!Double.isFinite(dt)||dt<=0){step=null;historyCurrent=0;return;}
        pack=owner.beginBatteryStep();step=BatteryPhysics.prepare(pack.chemistry(),pack.state(),dt);
        double old=g;g=1/step.resistance();
        if(network!=null&&g!=old)network.updateConductance(this,g-old);
        historyCurrent=-orientation*g*step.emf();
    }
    @Override public void addStaticResidual(IResidualAdder rhs){
        if(node1!=null)rhs.add(node1.getIndex(),-historyCurrent);
        if(node2!=null)rhs.add(node2.getIndex(),historyCurrent);
    }
    @Override public double current(){return active()?super.current()+historyCurrent:0;}
    @Override public void postUpperSolve(){
        if(step==null||!active()||!isConverged()){owner.cancelBatteryStep(pack);step=null;return;}
        double v=orientation*potentialDifference(),i=-orientation*current();
        var solved=step;step=null;owner.acceptBatteryStep(pack,solved,v,i);
    }
    @Override public void flipNodes(){super.flipNodes();orientation=-orientation;historyCurrent=-historyCurrent;}
}
