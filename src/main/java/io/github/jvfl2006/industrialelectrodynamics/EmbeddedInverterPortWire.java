package io.github.jvfl2006.industrialelectrodynamics;

// Embedded backend port of InverterPortWire; physics and callbacks unchanged.
import io.github.jvfl2006.industrialelectrodynamics.physics.AveragedInverterPort;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.AbstractElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook;

class EmbeddedInverterPortWire extends AbstractElectricWire implements ISolverHook {
    final IElectricNode referencePositive;
    private AveragedInverterPort model=new AveragedInverterPort(0,1,0);
    private double g=AveragedInverterPort.LEAK,intercept;
    private boolean reversed;
    EmbeddedInverterPortWire(IElectricNode p,IElectricNode n){super(p,n);referencePositive=p;}
    void configure(double target,double resistance,double limit){model=new AveragedInverterPort(target,resistance,limit);}
    void configureDirectional(double target,double resistance,double exportLimit,double absorbLimit){
        model=new AveragedInverterPort(target,resistance,exportLimit,absorbLimit);
    }
    void configureArmature(double target,double resistance,double shaftLimit){
        model=AveragedInverterPort.armature(target,resistance,shaftLimit);
    }
    void configureArmatureHistory(double emf,double target,double resistance,double shaftLimit){model=AveragedInverterPort.armature(target,resistance,shaftLimit,emf);}
    double target(){return model.target();}
    double currentLimit(){return model.limit();}
    @Override public boolean isSource(){return true;}
    @Override public double conductance(){return g;}
    @Override public double current(){if(network==null)return 0;double s=reversed?-1:1;return s*model.current(s*potentialDifference());}
    double orientedCurrent(){return getNode1()==referencePositive?current():-current();}
    @Override public boolean safeguardedNewton(){return false;}
    @Override public boolean reversibleTrialStamps(){return true;}
    @Override public void trialStamp(int iteration,boolean tangent){stampAtState(tangent);}
    @Override public void startIteration(int iteration){
        stampAtState(network!=null&&network.scaleAwareResiduals()&&safeguardedNewton()&&iteration>=8&&iteration%5!=4);
    }
    private void stampAtState(boolean tangent){
        if(network==null)return;double s=reversed?-1:1;
        double v=s*potentialDifference();
        var t=tangent?model.tangent(v):model.chord(v);
        double old=g;g=t.g();intercept=s*t.intercept();
        if(g!=old)network.updateConductanceExactly(this,g-old);
    }
    @Override public void addResidual(IResidualAdder r){
        if(node1.getIndex()>=0)r.add(node1.getIndex(),intercept);
        if(node2.getIndex()>=0)r.add(node2.getIndex(),-intercept);
    }
    @Override public void flipNodes(){super.flipNodes();reversed=!reversed;intercept=-intercept;}
}
