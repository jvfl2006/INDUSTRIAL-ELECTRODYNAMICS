package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.CoreMagnetics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
/** Implicit piecewise-linear magnetic branch. Newton trials do not mutate
 * accepted flux; the end-state determines the saturation segment. */
class EmbeddedSaturableCoreWire extends AbstractElectricWire implements ITimeAwareWire,ISolverHook,IOuterHook{
 private final CoreMagnetics core;
 private final CoreMagnetics.CompanionWorkspace companion=new CoreMagnetics.CompanionWorkspace();
 private double flux,lastVoltage,stepFlux,stepVoltage,intercept,stepL;
 private final io.github.jvfl2006.industrialelectrodynamics.physics.RingingGuard guard=new io.github.jvfl2006.industrialelectrodynamics.physics.RingingGuard();
 private boolean backwardEuler;
 private double stepEnergyResidual,stepNumericalLoss;
 double stepEnergyResidual(){return stepEnergyResidual;}
 double stepNumericalLoss(){return stepNumericalLoss;}
 boolean usesBackwardEuler(){return backwardEuler;}
 private double theta(){return backwardEuler?1:.5;}
 private static final double R=.001;
 EmbeddedSaturableCoreWire(CoreMagnetics c,IElectricNode a,IElectricNode z){super(a,z);core=c;stepL=c.inductance();}
 void restore(double flux,double lastVoltage){if(!Double.isFinite(flux)||!Double.isFinite(lastVoltage)||!Double.isFinite(core.energy(flux)))throw new IllegalArgumentException("invalid core history");this.flux=stepFlux=flux;this.lastVoltage=stepVoltage=lastVoltage;stepL=core.incremental(flux);}
 double fluxLinkage(){return flux;} double previousVoltage(){return lastVoltage;} double energy(){return core.energy(flux);}
 @Override public boolean isSource(){return true;}
 @Override public boolean safeguardedNewton(){return true;}
 @Override public double conductance(){double h=getDeltaTime()*theta();return h/(stepL+R*h);}
 private CoreMagnetics.CompanionWorkspace candidate(double voltage){
  core.companionInto(stepFlux,stepVoltage,voltage,getDeltaTime(),theta(),R,companion);return companion;
 }
 @Override public void preSolve(){
  double old=conductance();stepFlux=flux;stepVoltage=lastVoltage;backwardEuler=guard.damping();
  var p=candidate(potentialDifference());stepL=p.inductance();intercept=p.intercept();
  if(network!=null&&conductance()!=old)network.updateConductanceExactly(this,conductance()-old);
 }
 @Override public boolean reversibleTrialStamps(){return true;}
    @Override public void startIteration(int iteration){
  if(!active())return;double old=conductance();var p=candidate(potentialDifference());
  stepL=p.inductance();intercept=p.intercept();
  if(conductance()!=old)network.updateConductanceExactly(this,conductance()-old);
 }
 @Override public void addResidual(IResidualAdder rhs){if(node1!=null&&node1.getIndex()>=0)rhs.add(node1.getIndex(),intercept);if(node2!=null&&node2.getIndex()>=0)rhs.add(node2.getIndex(),-intercept);}
 private boolean active(){return network!=null&&(node1==null||(!network.isLeaf(node1)&&node1.getIndex()>=0))&&(node2==null||(!network.isLeaf(node2)&&node2.getIndex()>=0));}
 @Override public double current(){return active()?candidate(potentialDifference()).current():0;}
 @Override public void postUpperSolve(){
  if(!active()||!isConverged())return;
  var p=candidate(potentialDifference());double i=p.current(),v=potentialDifference()-R*i,dt=getDeltaTime();
  double heat=i*(R*i*dt);
  if(!Double.isFinite(v)||!Double.isFinite(heat))throw new ArithmeticException("invalid virtual magnetic ledger");
  double delta=core.energy(p.flux())-core.energy(stepFlux);
  double deltaFlux=p.flux()-stepFlux;
  double trapezoidalWork=.5*(core.current(stepFlux)+i)*deltaFlux;
  // Across a saturation knee, the trapezoidal current quadrature is not
  // exact; retain the signed defect for diagnosis instead of clipping it.
  stepEnergyResidual=trapezoidalWork-delta;
  stepNumericalLoss=backwardEuler?Math.max(0,i*deltaFlux-delta):0;
  if(!Double.isFinite(stepEnergyResidual)||!Double.isFinite(stepNumericalLoss))throw new ArithmeticException("nonfinite magnetic integration audit");
  flux=p.flux();lastVoltage=v;guard.sample(v);onDissipated(heat);
 }
 protected void onDissipated(double joules){}
 @Override public void flipNodes(){super.flipNodes();flux=-flux;lastVoltage=-lastVoltage;stepFlux=-stepFlux;stepVoltage=-stepVoltage;intercept=-intercept;}
}
