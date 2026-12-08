package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.LightningGamePulse;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;

/** Temporary MNA source, retired after one logical tick. Not a persistent generator
 * or an artificial permanent grounding connection. */
final class EmbeddedLightningPulseWire extends AbstractElectricWire implements ITimeAwareWire,IOuterHook,IStaticResidual {
    private final LightningGamePulse.Profile profile;
    private LightningGamePulse.Step pending;
    private double chargeV,elapsed,g=1e-9,history,delivered,loss;
    private int orientation=1;
    private boolean fault,settled;
    EmbeddedLightningPulseWire(IElectricNode a,IElectricNode b,LightningGamePulse.Profile profile){
        super(a,b);this.profile=profile;chargeV=profile.peak();
    }
    @Override public boolean isSource(){return true;}
    @Override public double conductance(){return g;}
    private boolean active(){return network!=null&&(node1==null||(!network.isLeaf(node1)&&node1.getIndex()>=0))&&(node2==null||(!network.isLeaf(node2)&&node2.getIndex()>=0));}
    @Override public void preSolve(){
        double dt=getDeltaTime(),old=g;pending=null;g=1e-9;history=0;
        if(settled&&!fault&&elapsed<profile.duration()&&Double.isFinite(dt)&&dt>0){
            pending=LightningGamePulse.prepare(profile,chargeV,dt);
            g=1/pending.resistance();history=-orientation*g*pending.emf();
        }
        if(network!=null&&old!=g){
            // updateConductance handles two indexed nodes only. An earth-return
            // pulse has a single diagonal stamp, not a synthetic floating node.
            if(node1==null||node2==null){
                var n=node1==null?node2:node1;
                if(n!=null&&n.getIndex()>=0&&!network.isLeaf(n))network.alterConductanceMatrix(n.getIndex(),n.getIndex(),g-old);
            }else network.updateConductance(this,g-old);
        }
    }
    @Override public void addStaticResidual(IResidualAdder rhs){
        if(node1!=null&&node1.getIndex()>=0)rhs.add(node1.getIndex(),-history);
        if(node2!=null&&node2.getIndex()>=0)rhs.add(node2.getIndex(),history);
    }
    @Override public double current(){return active()?super.current()+history:0;}
    @Override public void postUpperSolve(){
        var step=pending;pending=null;
        // Adding a source deliberately triggers a solver warm-up step. Do not
        // discharge the reservoir until the unchanged network has converged.
        if(!settled){settled=active()&&isConverged();return;}
        if(step==null)return;elapsed+=step.dt();
        if(!active()||!isConverged()){fault=true;return;}
        try{
            var r=LightningGamePulse.advance(profile,step,orientation*potentialDifference(),-orientation*current());
            chargeV=r.voltage();delivered+=r.deliveredJ();loss+=r.dissipatedJ();
        }catch(IllegalArgumentException ex){fault=true;}
    }
    @Override public void flipNodes(){super.flipNodes();orientation=-orientation;history=-history;}
    double deliveredJ(){return delivered;}
    double dissipatedJ(){return loss;}
    double remainingJ(){return .5*profile.capacitance()*chargeV*chargeV;}
    boolean fault(){return fault;}
}
