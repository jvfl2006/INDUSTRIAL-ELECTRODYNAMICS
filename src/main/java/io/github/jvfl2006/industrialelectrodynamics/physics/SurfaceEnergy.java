package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Finite virtual surface-energy state for an isolated game structure.
 * Only already-debited energy enters. No signed DC voltage or actual RF
 * circuit is inferred from this state. */
public final class SurfaceEnergy {
 public record Deposit(double accepted,double dissipated){}
 public record Transfer(double removed,double retained,double dissipated){}
 public static final double MAX_FIELD=3;
 private final double capacity;private double stored;
 public SurfaceEnergy(double capacity){if(!Double.isFinite(capacity)||capacity<=0)throw new IllegalArgumentException("capacity");this.capacity=capacity;}
 public double stored(){return stored;}public double capacity(){return capacity;}
 private static double finite(double j){return Double.isFinite(j)?Math.max(0,j):0;}
 public Deposit deposit(double joules,double fraction){
  double j=finite(joules),a=Math.min(capacity-stored,j*DischargeDynamics.clamp01(fraction));stored+=a;return new Deposit(a,j-a);
 }
 public double dissipate(double dt,double decay){
  if(!Double.isFinite(dt)||dt<=0||!Double.isFinite(decay)||decay<=0)return 0;
  double j=stored*(-Math.expm1(-dt/decay));stored-=j;return j;
 }
 public double withdraw(double request){double j=Math.min(stored,finite(request));stored-=j;return j;}
 /** Normalized capacitance and potential, not farads or volts. */
 public double capacitance(){return 2*capacity/(MAX_FIELD*MAX_FIELD);}
 public double field(){return Math.sqrt(2*stored/capacitance());}
 public double charge(){return capacitance()*field();}
 /** Passive equalization conserves equivalent charge; the energy decrease is channel loss. */
 public Transfer equalize(SurfaceEnergy other){
  if(other==null||other==this||field()-other.field()<=1e-9)return new Transfer(0,0,0);
  double c1=capacitance(),c2=other.capacitance();
  double common=(charge()+other.charge())/(c1+c2);
  double next1=Math.min(capacity,.5*c1*common*common),next2=Math.min(other.capacity,.5*c2*common*common);
  double removed=Math.max(0,stored-next1),retained=Math.max(0,next2-other.stored);
  if(removed<=0||retained>removed+1e-8)return new Transfer(0,0,0);
  retained=Math.min(removed,retained);stored-=removed;other.stored+=retained;
  return new Transfer(removed,retained,removed-retained);
 }
 public double dischargeToReference(double sustainingField){
  if(!Double.isFinite(sustainingField))return 0;
  double v=Math.max(0,Math.min(field(),sustainingField));
  return withdraw(Math.max(0,stored-.5*capacitance()*v*v));
 }
 public static double capacityForSurface(int exposedFaces){
  if(exposedFaces<=0)throw new IllegalArgumentException("surface");
  return 400*Math.sqrt(exposedFaces/6.0);
 }
 public static double leakageSeconds(double soil,double material,boolean wet){
  double q=DischargeDynamics.clamp01(soil);
  if(q>0)return .35/q;
  double m=Double.isFinite(material)?Math.max(.1,material):1;
  return (wet?30:120)/m;
 }
}
