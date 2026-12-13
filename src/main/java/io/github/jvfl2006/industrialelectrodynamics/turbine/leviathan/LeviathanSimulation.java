package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.Objects;
/** Headless single-owner virtual tick engine. Not a Minecraft block entity.
 * Load and drag requests are work per tick, not torque or an external reservation.
 * Runtime integration must supply measured load and calibrated profile. */
public final class LeviathanSimulation {
 public enum Status{STOPPED,ACCELERATING,RUNNING,COASTING,NO_STEAM,EXHAUST_BLOCKED,TRIPPED,UNAVAILABLE}
 public record Limits(double inertia,double maxRpm,double maxMbPerTick){
  public Limits{if(!Double.isFinite(inertia)||inertia<=0||!Double.isFinite(maxRpm)||maxRpm<=0||!Double.isFinite(maxMbPerTick)||maxMbPerTick<0||maxMbPerTick>Integer.MAX_VALUE)throw new IllegalArgumentException("limits");}
 }
 public record Reading(Status status,double rpm,double opening,double deliveredJ,LeviathanSteamCircuit.Snapshot fluids,LeviathanWorkLedger.Snapshot energy){}
 private final LeviathanSteamCircuit circuit;
 private final SteamProfile profile;
 private final Limits limits;
 private final LeviathanAdmission admission=new LeviathanAdmission();
 private final LeviathanWorkLedger ledger=new LeviathanWorkLedger();
 private LeviathanRotorDynamics.State rotor=new LeviathanRotorDynamics.State(0);
 private LeviathanGovernor.State control=new LeviathanGovernor.State(0,0);
 private double rpm;private boolean tripped;
 public record Persistent(LeviathanSteamCircuit.Snapshot fluids,LeviathanWorkLedger.Persistent energy,LeviathanGovernor.State control,boolean tripped){}
 public Persistent persist(){return new Persistent(circuit.snapshot(),ledger.persist(),control,tripped);}
 public void restore(Persistent saved){
  Objects.requireNonNull(saved);Objects.requireNonNull(saved.energy());Objects.requireNonNull(saved.control());
  double nextRpm=Math.sqrt(saved.energy().kineticJ()/limits.inertia()*2)*30/Math.PI;
  if(!Double.isFinite(nextRpm)||nextRpm>limits.maxRpm()+1e-6)throw new IllegalArgumentException("saved rotor beyond game limit");
  if(saved.tripped()&&saved.control().opening()!=0)throw new IllegalArgumentException("tripped with open admission");
  circuit.restore(saved.fluids());ledger.restore(saved.energy());rotor=new LeviathanRotorDynamics.State(saved.energy().kineticJ());
  rpm=nextRpm;control=saved.control();tripped=saved.tripped();admission.reset();
 }
 public double rpm(){return rpm;}
 public double kineticJ(){return rotor.kineticJ();}
 public double availableTorque(double maximumNm,double dt){
  if(!Double.isFinite(maximumNm)||maximumNm<0||!Double.isFinite(dt)||dt<=0)throw new IllegalArgumentException("shaft limits");
  double omega=rpm*Math.PI/30;
  return omega>1e-9?Math.min(maximumNm,rotor.kineticJ()/(omega*dt)):0;
 }
 /** Signed impulse from the remote generator through an engaged shaft coupling.
  * Positive generator torque drains the turbine, negative torque back-drives it.
  * Only actual changes in stored turbine energy reach the conserved work ledger. */
 public void shaftTorque(double torqueOnGeneratorNm,double dt){
  if(!Double.isFinite(torqueOnGeneratorNm)||!Double.isFinite(dt)||dt<=0)
   throw new IllegalArgumentException("invalid coupled torque");
  double omega=rpm*Math.PI/30;
  // A generator can overspeed its own shaft, but the turbine cannot accept
  // more kinetic energy than its rated speed. Excess is dissipated in the clutch.
  double nextOmega=Math.min(limits.maxRpm()*Math.PI/30,Math.max(0,omega-torqueOnGeneratorNm*dt/limits.inertia()));
  double nextKinetic=.5*limits.inertia()*nextOmega*nextOmega;
  ledger.transferShaft(nextKinetic);
  rotor=new LeviathanRotorDynamics.State(nextKinetic);
  rpm=nextOmega*30/Math.PI;
 }
 /** Immediate actual work withdrawal, without spending another batch of steam. */
 public double drawWork(double demandJ){
  var step=LeviathanRotorDynamics.step(rotor,limits.inertia(),0,demandJ,0,limits.maxRpm());
  ledger.record(null,step);rotor=step.next();rpm=step.rpm();return step.deliveredWorkJ();
 }
 public LeviathanSimulation(LeviathanSteamCircuit circuit,SteamProfile profile,Limits limits){
  this.circuit=Objects.requireNonNull(circuit);this.profile=profile;this.limits=Objects.requireNonNull(limits);
 }
 public void trip(){tripped=true;closeAdmission();}
 /** Immediate stop-valve closure for the shaft brake, without latching the emergency trip. */
 public void closeAdmission(){control=new LeviathanGovernor.State(0,0);admission.reset();}
 public boolean resetTrip(){if(rpm>1)return false;tripped=false;return true;}
 public Reading tick(LeviathanGovernor.Settings settings,double demandJ,double dragJ,boolean formed){
  var grade=circuit.snapshot().inletGrade();return tick(settings,demandJ,dragJ,formed,grade==null?null:grade.next(),limits.maxMbPerTick(),1e12);
 }
 public Reading tick(LeviathanGovernor.Settings settings,double demandJ,double dragJ,boolean formed,SteamGrade target,double maxMbPerTick,double maxTorqueNm){
  if(!Double.isFinite(maxTorqueNm)||maxTorqueNm<0||!Double.isFinite(maxMbPerTick)||maxMbPerTick<0||maxMbPerTick>limits.maxMbPerTick())throw new IllegalArgumentException("shaft limits");
  Objects.requireNonNull(settings);
  if(settings.mode()==LeviathanGovernor.Mode.TRIP)trip();
  if(!formed||profile==null){control=new LeviathanGovernor.State(0,0);admission.reset();}
  else if(!tripped)control=LeviathanGovernor.step(settings,control,rpm,.05);
  int quota=admission.allowance(circuit.snapshot().inletGrade(),target,control.opening(),maxMbPerTick);
  var plan=formed&&profile!=null&&!tripped&&quota>0?circuit.prepare(quota,profile,target):null;
  var budget=plan==null?null:plan.budget();
  if(budget!=null){
   double dt=.05,omega=rpm*Math.PI/30;
   double available=Math.min(budget.shaftAvailableJ(),maxTorqueNm*(omega*dt+.5*maxTorqueNm/limits.inertia()*dt*dt));
   budget=new SteamExpansion.Budget(budget.inputJ(),budget.exhaustJ(),available,budget.rejectedJ()+budget.shaftAvailableJ()-available);
  }
  double previous=rpm;
  var step=LeviathanRotorDynamics.step(rotor,limits.inertia(),budget==null?0:budget.shaftAvailableJ(),formed?demandJ:0,dragJ,limits.maxRpm());
  // Single-thread owner: no callbacks between ledger acceptance and reservoir commit.
  ledger.record(budget,step);
  if(plan!=null&&!circuit.commit(plan))throw new IllegalStateException("reservoir changed during tick");
  rotor=step.next();rpm=step.rpm();
  Status status;
  if(tripped)status=Status.TRIPPED;
  else if(!formed||profile==null)status=Status.UNAVAILABLE;
  else if(plan==null&&quota>0&&circuit.snapshot().inletMb()>0)status=Status.EXHAUST_BLOCKED;
  else if(plan==null&&control.opening()>0&&circuit.snapshot().inletMb()==0)status=Status.NO_STEAM;
  else if(rpm==0)status=Status.STOPPED;
  else if(plan==null)status=Status.COASTING;
  else if(rpm>previous+1e-6)status=Status.ACCELERATING;
  else status=Status.RUNNING;
  return new Reading(status,rpm,control.opening(),step.deliveredWorkJ(),circuit.snapshot(),ledger.snapshot());
 }
}
