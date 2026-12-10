package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Game thermal calibration. A resistor is passive; only solved positive V*I contributes heat. */
public final class ResistorPhysics {
 private ResistorPhysics(){}
 public static final double AMBIENT=20, OPEN_R=GridProtection.OPEN_R;
 public record Profile(double minOhms,double maxOhms,double defaultOhms,double watts,double volts,double amps,double heatCapacity,double nominalRise,double failureC,double alpha,String material){
  public Profile{
   if(!(minOhms>0&&maxOhms>=defaultOhms&&defaultOhms>=minOhms&&watts>0&&volts>0&&amps>0&&heatCapacity>0&&nominalRise>0&&failureC>AMBIENT+nominalRise&&alpha>=0))throw new IllegalArgumentException("resistor profile");
  }
  public boolean valid(double r){return Double.isFinite(r)&&r>=minOhms&&r<=maxOhms;}
  public double cooling(){return watts/nominalRise;}
 }
 public record State(double celsius,double energy,double damage,boolean failed){
  public static final State COLD=new State(AMBIENT,0,0,false);
 }
 public static double resistance(Profile p,double base,State s){
  if(s.failed)return OPEN_R;
  return base*Math.max(.1,1+p.alpha*(s.celsius-AMBIENT));
 }
 public static State restore(double c,double energy,double damage,boolean failed,Profile p){
  if(!Double.isFinite(c)||!Double.isFinite(energy)||!Double.isFinite(damage))throw new ArithmeticException("nonfinite virtual resistor state");
  return new State(Math.max(AMBIENT,Math.min(1e6,c)),Math.max(0,Math.min(1e15,energy)),Math.max(0,Math.min(1,damage)),failed||damage>=1||c>=p.failureC);
 }
 /** Exact constant-input solution of C*dT/dt=P-G*(T-Ta), stable at every solver timestep. */
 public static State advance(Profile p,State s,double v,double i,double dt){
  if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0)return s;
  double joules=GridProtection.dissipated(v,i,dt), power=joules/dt;
  double a=-Math.expm1(-p.cooling()*dt/p.heatCapacity);
  double c=AMBIENT+(s.celsius-AMBIENT)*(1-a)+power/p.cooling()*a;
  double overV=Math.max(0,Math.abs(v)/(p.volts*Math.sqrt(2))-1);
  double overI=Math.max(0,Math.abs(i)/(p.amps*Math.sqrt(2))-1);
  double damage=s.failed?s.damage:Math.min(1,s.damage+(overV*overV+overI*overI)*dt/5);
  return restore(c,s.energy+joules,damage,s.failed,p);
 }
 public static double thermalEnergy(Profile p,State s){return (s.celsius-AMBIENT)*p.heatCapacity;}
}
