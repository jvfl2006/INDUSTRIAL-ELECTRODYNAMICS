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
 public LeviathanSimulation(LeviathanSteamCircuit circuit,SteamProfile profile,Limits limits){
  this.circuit=Objects.requireNonNull(circuit);this.profile=profile;this.limits=Objects.requireNonNull(limits);
 }
 public void trip(){tripped=true;control=new LeviathanGovernor.State(0,0);admission.reset();}
 public boolean resetTrip(){if(rpm>1)return false;tripped=false;return true;}
 public Reading tick(LeviathanGovernor.Settings settings,double demandJ,double dragJ,boolean formed){
  Objects.requireNonNull(settings);
  if(settings.mode()==LeviathanGovernor.Mode.TRIP)trip();
  if(!formed||profile==null){control=new LeviathanGovernor.State(0,0);admission.reset();}
  else if(!tripped)control=LeviathanGovernor.step(settings,control,rpm,.05);
  int quota=admission.allowance(circuit.snapshot().inletGrade(),control.opening(),limits.maxMbPerTick());
  var plan=formed&&profile!=null&&!tripped&&quota>0?circuit.prepare(quota,profile):null;
  var budget=plan==null?null:plan.budget();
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
