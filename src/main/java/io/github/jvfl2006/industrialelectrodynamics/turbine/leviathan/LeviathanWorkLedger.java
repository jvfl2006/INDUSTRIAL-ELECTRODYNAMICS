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
 private Sum delivered=new Sum(0,0),rejected=new Sum(0,0),exhaust=new Sum(0,0),shaftInput=new Sum(0,0);
 private double kinetic;
 public record Snapshot(double deliveredJ,double rejectedJ,double exhaustJ,double kineticJ,double shaftInputJ){
  public double accountedJ(){return deliveredJ+rejectedJ+exhaustJ+kineticJ-shaftInputJ;}
 }
 public record Persistent(double deliveredJ,double deliveredCorrection,double rejectedJ,double rejectedCorrection,double exhaustJ,double exhaustCorrection,double kineticJ,double shaftInputJ,double shaftInputCorrection){
  /** Legacy 172.45 NBT carries zero external mechanical work. */
  public Persistent(double deliveredJ,double deliveredCorrection,double rejectedJ,double rejectedCorrection,double exhaustJ,double exhaustCorrection,double kineticJ){
   this(deliveredJ,deliveredCorrection,rejectedJ,rejectedCorrection,exhaustJ,exhaustCorrection,kineticJ,0,0);
  }
  public Persistent{
   valid(deliveredJ,deliveredCorrection);valid(rejectedJ,rejectedCorrection);valid(exhaustJ,exhaustCorrection);valid(shaftInputJ,shaftInputCorrection);
   if(!Double.isFinite(kineticJ)||kineticJ<0||!Double.isFinite(deliveredJ+rejectedJ+exhaustJ+kineticJ))throw new IllegalArgumentException("invalid ledger total");
  }
  private static void valid(double total,double correction){
   if(!Double.isFinite(total)||total<0||!Double.isFinite(correction)||Math.abs(correction)>Math.max(Math.ulp(total)*2,Double.MIN_VALUE))throw new IllegalArgumentException("invalid compensated reservoir");
  }
 }
 public Persistent persist(){return new Persistent(delivered.value(),delivered.correction(),rejected.value(),rejected.correction(),exhaust.value(),exhaust.correction(),kinetic,shaftInput.value(),shaftInput.correction());}
 public void restore(Persistent s){
  java.util.Objects.requireNonNull(s);delivered=new Sum(s.deliveredJ(),s.deliveredCorrection());rejected=new Sum(s.rejectedJ(),s.rejectedCorrection());exhaust=new Sum(s.exhaustJ(),s.exhaustCorrection());shaftInput=new Sum(s.shaftInputJ(),s.shaftInputCorrection());kinetic=s.kineticJ();
 }
 public Snapshot snapshot(){return new Snapshot(delivered.value(),rejected.value(),exhaust.value(),kinetic,shaftInput.value());}
 /** External shaft exchange. An electric motor can put real energy back in the
  * steam turbine; that energy is tracked separately from admitted steam energy. */
 public void transferShaft(double nextKineticJ){
  if(!Double.isFinite(nextKineticJ)||nextKineticJ<0)throw new IllegalArgumentException("invalid shaft energy");
  double difference=nextKineticJ-kinetic;
  if(difference>0)shaftInput=shaftInput.add(difference);
  else if(difference<0)delivered=delivered.add(-difference);
  kinetic=nextKineticJ;
 }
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
