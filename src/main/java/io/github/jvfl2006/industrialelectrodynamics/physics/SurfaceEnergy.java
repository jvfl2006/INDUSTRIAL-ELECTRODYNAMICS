package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Finite virtual surface-energy state for an isolated game structure.
 * Only already-debited energy enters. No signed DC voltage or actual RF
 * circuit is inferred from this state. */
public final class SurfaceEnergy {
 public record Deposit(double accepted,double dissipated){}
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
 public double field(){return RFDischarge.field(stored);}
}
