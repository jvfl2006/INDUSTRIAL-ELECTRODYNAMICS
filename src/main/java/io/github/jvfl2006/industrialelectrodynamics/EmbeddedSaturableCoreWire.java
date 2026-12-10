package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.CoreMagnetics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.AbstractElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ITimeAwareWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
/** Local piecewise-linear tangent companion. Crossing the knee is an explicit one-step
 * approximation; energy and convergence must be verified at the configured microstep rate. */
class EmbeddedSaturableCoreWire extends AbstractElectricWire implements ITimeAwareWire,IStaticResidual,IOuterHook{
 private final CoreMagnetics core;
 private double flux,lastVoltage,history,stepL;
 private final io.github.jvfl2006.industrialelectrodynamics.physics.RingingGuard guard=new io.github.jvfl2006.industrialelectrodynamics.physics.RingingGuard();
 private boolean backwardEuler;
 private double theta(){return backwardEuler?1:.5;}
 private static final double R=.001;
 EmbeddedSaturableCoreWire(CoreMagnetics c,IElectricNode a,IElectricNode z){super(a,z);core=c;stepL=c.inductance();}
 void restore(double flux,double lastVoltage){if(!Double.isFinite(flux)||!Double.isFinite(lastVoltage)||!Double.isFinite(core.energy(flux)))throw new IllegalArgumentException("invalid core history");this.flux=flux;this.lastVoltage=lastVoltage;stepL=core.incremental(flux);}
 double fluxLinkage(){return flux;} double previousVoltage(){return lastVoltage;} double energy(){return core.energy(flux);}
 private double L(){return stepL>0?stepL:1;}
 @Override public boolean isSource(){return true;}
 @Override public double conductance(){double k=getDeltaTime()*theta()/L();return k/(1+R*k);}
 @Override public void preSolve(){double old=conductance();stepL=core.incremental(flux);backwardEuler=guard.damping();double delta=conductance()-old;if(network!=null&&Math.abs(delta)>0)network.updateConductanceExactly(this,delta);}
 @Override public void addStaticResidual(IResidualAdder rhs){double k=getDeltaTime()*theta()/L();history=(core.current(flux)+(backwardEuler?0:k*lastVoltage))/(1+R*k);if(node1!=null)rhs.add(node1.getIndex(),-history);if(node2!=null)rhs.add(node2.getIndex(),history);}
 private boolean active(){return network!=null&&(node1==null||(!network.isLeaf(node1)&&node1.getIndex()>=0))&&(node2==null||(!network.isLeaf(node2)&&node2.getIndex()>=0));}
 @Override public double current(){return active()?super.current()+history:0;}
 @Override public void postUpperSolve(){
  if(!active()||!isConverged())return;
  double i=current(),v=potentialDifference()-R*i,dt=getDeltaTime();
  double next=flux+dt*((1-theta())*lastVoltage+theta()*v);
  if(!Double.isFinite(next)||!Double.isFinite(i)||!Double.isFinite(v)||!Double.isFinite(dt)||dt<=0)
   throw new ArithmeticException("invalid virtual magnetic history");
  double heat=i*(R*i*dt);
  if(!Double.isFinite(core.energy(next))||!Double.isFinite(heat))throw new ArithmeticException("invalid virtual magnetic ledger");
  flux=next;lastVoltage=v;guard.sample(v);onDissipated(heat);
 }
 protected void onDissipated(double joules){}
 @Override public void flipNodes(){super.flipNodes();flux=-flux;lastVoltage=-lastVoltage;history=-history;}
}
