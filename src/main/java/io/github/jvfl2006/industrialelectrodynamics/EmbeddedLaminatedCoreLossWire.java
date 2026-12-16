package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.LaminatedCoreLoss;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import java.util.function.DoubleConsumer;
/** Passive shunt in parallel with the magnetizing branch. Only accepted steps
 * enter the physical loss ledger; no energy is subtracted outside the circuit. */
final class EmbeddedLaminatedCoreLossWire extends AbstractElectricWire implements ISolverHook,IOuterHook{
    private final LaminatedCoreLoss model;
    private final EmbeddedSaturableCoreWire core;
    private final DoubleConsumer acceptedHeat;
    private double g,linkage;
    EmbeddedLaminatedCoreLossWire(LaminatedCoreLoss model,EmbeddedSaturableCoreWire core,IElectricNode a,IElectricNode b,DoubleConsumer acceptedHeat){
        super(a,b);this.model=model;this.core=core;this.acceptedHeat=acceptedHeat;g=model.conductance(0,0);
    }
    @Override public boolean isSource(){return true;}
    @Override public double conductance(){return g;}
    @Override public void preSolve(){linkage=core.fluxLinkage();}
    @Override public boolean reversibleTrialStamps(){return true;}
    @Override public void startIteration(int iteration){
        if(network==null||node1==null||node2==null||node1.getIndex()<0||node2.getIndex()<0)return;
        double next=model.conductance(linkage,potentialDifference()),old=g;
        if(!Double.isFinite(next)||next<=0)throw new ArithmeticException("invalid laminated core conductance");
        g=next;if(next!=old)network.updateConductanceExactly(this,next-old);
    }
    @Override public void postUpperSolve(){
        if(!isConverged())return;
        double v=potentialDifference(),heat=v*v*g*network.getDeltaTime();
        if(!Double.isFinite(heat)||heat<0)throw new ArithmeticException("invalid laminated core heat");
        acceptedHeat.accept(heat);
    }
}
