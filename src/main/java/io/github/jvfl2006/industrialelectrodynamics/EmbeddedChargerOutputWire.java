package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.LeadChargerControl;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.AbstractElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook;

/** Nonlinear, current-limited, non-sinking output. */
final class EmbeddedChargerOutputWire extends AbstractElectricWire implements ISolverHook {
    private final IElectricNode positive;
    private double target,limit,g=LeadChargerControl.LEAK,intercept;
    private boolean reversed;
    EmbeddedChargerOutputWire(IElectricNode p,IElectricNode n){super(p,n);positive=p;}
    void configure(double v,double a){target=v;limit=a;}
    @Override public boolean isSource(){return true;}
    @Override public double conductance(){return g;}
    @Override public double current(){if(network==null)return 0;double s=reversed?-1:1;return s*LeadChargerControl.outputCurrent(s*potentialDifference(),target,limit);}
    double orientedCurrent(){return getNode1()==positive?current():-current();}
    @Override public boolean reversibleTrialStamps(){return true;}
    @Override public void startIteration(int iteration){
        if(network==null)return;double s=reversed?-1:1,v=s*potentialDifference();if(!Double.isFinite(v))return;
        var c=LeadChargerControl.chord(v,target,limit);double old=g;g=c.g();intercept=s*c.intercept();
        if(old!=g)network.updateConductance(this,g-old);
    }
    @Override public void addResidual(IResidualAdder r){
        if(node1.getIndex()>=0)r.add(node1.getIndex(),intercept);
        if(node2.getIndex()>=0)r.add(node2.getIndex(),-intercept);
    }
    @Override public void flipNodes(){super.flipNodes();reversed=!reversed;intercept=-intercept;}
}
