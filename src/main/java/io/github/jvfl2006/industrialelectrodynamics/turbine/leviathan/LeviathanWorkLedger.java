package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
/** Game energy destinations. Input totals are derived, not separately accumulated. */
public final class LeviathanWorkLedger {
 private record Sum(double value,double correction){
  Sum add(double x){
   if(!Double.isFinite(x)||x<0)throw new IllegalArgumentException("invalid ledger increment");
   double y=x-correction,t=value+y;
   if(!Double.isFinite(t))throw new IllegalArgumentException("ledger overflow");
   return new Sum(t,(t-value)-y);
  }
 }
 private Sum delivered=new Sum(0,0),rejected=new Sum(0,0),exhaust=new Sum(0,0);
 private double kinetic;
 public record Snapshot(double deliveredJ,double rejectedJ,double exhaustJ,double kineticJ){
  public double accountedJ(){return deliveredJ+rejectedJ+exhaustJ+kineticJ;}
 }
 public Snapshot snapshot(){return new Snapshot(delivered.value(),rejected.value(),exhaust.value(),kinetic);}
 public void record(SteamExpansion.Budget steam,LeviathanRotorDynamics.Step step){
  double input=steam==null?0:steam.inputJ(),out=steam==null?0:steam.exhaustJ();
  double loss=(steam==null?0:steam.rejectedJ())+step.frictionJ()+step.brakingJ()+step.unusedSteamWorkJ();
  double expected=kinetic+input,actual=out+loss+step.deliveredWorkJ()+step.next().kineticJ();
  if(!Double.isFinite(expected)||!Double.isFinite(actual)||Math.abs(expected-actual)>Math.max(1e-7,Math.abs(expected)*1e-10))throw new IllegalArgumentException("unbalanced tick");
  var nd=delivered.add(step.deliveredWorkJ());var nr=rejected.add(loss);var ne=exhaust.add(out);
  if(!Double.isFinite(nd.value()+nr.value()+ne.value()+step.next().kineticJ()))throw new IllegalArgumentException("total overflow");
  delivered=nd;rejected=nr;exhaust=ne;kinetic=step.next().kineticJ();
 }
}
