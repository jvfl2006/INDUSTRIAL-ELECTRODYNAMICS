package io.github.jvfl2006.industrialelectrodynamics;

// Embedded backend port of BatteryPortWire; physics and callbacks unchanged.

import io.github.jvfl2006.industrialelectrodynamics.battery.BatteryPhysics;
import io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry;
import io.github.jvfl2006.industrialelectrodynamics.battery.BatteryProfile;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.AbstractElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ITimeAwareWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IStaticResidual;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder;

/** Bidirectional Norton companion; both terminals float. No independent earth reference. */
final class EmbeddedBatteryPortWire extends AbstractElectricWire implements ITimeAwareWire,IOuterHook,IStaticResidual {
    record Pack(BatteryProfile profile,BatteryPhysics.State state,boolean reversed,boolean isolated){
        Pack(BatteryProfile profile,BatteryPhysics.State state,boolean reversed){this(profile,state,reversed,false);}
        Pack(BatteryChemistry chemistry,BatteryPhysics.State state){this(BatteryProfile.reference(chemistry),state,false);}
        BatteryChemistry chemistry(){return profile.chemistry;}
        Pack withState(BatteryPhysics.State next){return new Pack(profile,next,reversed,isolated);}
        Pack withIsolation(boolean value){return new Pack(profile,state,reversed,value);}
    }
    interface Host {
        Pack beginBatteryStep();
        void cancelBatteryStep(Pack expected);
        boolean acceptBatteryStep(Pack expected,BatteryPhysics.Step step,double v,double i);
    }
    private final Host owner;
    private Pack pack;
    private BatteryPhysics.Step step;
    private double g=1/BatteryPhysics.OPEN_R,historyCurrent;
    private int orientation=1;
    EmbeddedBatteryPortWire(Host owner,IElectricNode positive,IElectricNode negative){super(positive,negative);this.owner=owner;}
    @Override public boolean isSource(){return true;}
    @Override public double conductance(){return g;}
    private boolean active(){return network!=null&&(node1==null||(!network.isLeaf(node1)&&node1.getIndex()>=0))
        &&(node2==null||(!network.isLeaf(node2)&&node2.getIndex()>=0));}
    @Override public void preSolve(){
        if(pack!=null)owner.cancelBatteryStep(pack);
        double dt=getDeltaTime();
        if(!Double.isFinite(dt)||dt<=0){step=null;historyCurrent=0;double old=g;g=1/BatteryPhysics.OPEN_R;if(network!=null&&old!=g)network.updateConductance(this,g-old);return;}
        pack=owner.beginBatteryStep();step=BatteryPhysics.prepare(pack.profile(),pack.state(),dt,pack.isolated());
        double old=g;g=1/step.resistance();
        if(network!=null&&g!=old)network.updateConductance(this,g-old);
        historyCurrent=-polarity()*g*step.emf();
    }
    @Override public void addStaticResidual(IResidualAdder rhs){
        if(node1!=null&&node1.getIndex()>=0)rhs.add(node1.getIndex(),-historyCurrent);
        if(node2!=null&&node2.getIndex()>=0)rhs.add(node2.getIndex(),historyCurrent);
    }
    @Override public double current(){return active()?super.current()+historyCurrent:0;}
    @Override public void postUpperSolve(){
        if(step==null||!active()||!isConverged()){owner.cancelBatteryStep(pack);step=null;return;}
        double v=polarity()*potentialDifference(),i=-polarity()*current();
        var solved=step;step=null;
        if(!owner.acceptBatteryStep(pack,solved,v,i))
            throw new ArithmeticException("battery rejected accepted electrical substep");
    }
    private int polarity(){return orientation*(pack!=null&&pack.reversed()?-1:1);}
    @Override public void flipNodes(){super.flipNodes();orientation=-orientation;historyCurrent=-historyCurrent;}
}
