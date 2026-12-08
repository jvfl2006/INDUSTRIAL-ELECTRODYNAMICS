package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Piecewise-linear anhysteretic magnetic curve, calibrated for the block game.
 * Flux linkage is volt-second, current is ampere; energy is integral i d(lambda).
 * No real steel grade or hysteresis fit is implied.
 */
public record CoreMagnetics(double inductance,double knee,double saturatedInductance){
 public CoreMagnetics{
  if(!Double.isFinite(inductance)||!Double.isFinite(knee)||!Double.isFinite(saturatedInductance)||inductance<=0||knee<=0||saturatedInductance<=0||saturatedInductance>inductance)throw new IllegalArgumentException();
 }
 public double current(double flux){
  double a=Math.abs(flux);double i=a<=knee?a/inductance:knee/inductance+(a-knee)/saturatedInductance;
  return Math.copySign(i,flux);
 }
 public double incremental(double flux){return Math.abs(flux)<knee?inductance:saturatedInductance;}
 public double energy(double flux){double x=Math.abs(flux);if(x<=knee)return x*x/(2*inductance);double d=x-knee;return knee*knee/(2*inductance)+knee/inductance*d+d*d/(2*saturatedInductance);}
 public static final int MAX_SEGMENTS=384;
 public static CoreMagnetics forCore(int turns,int segments){
  return forCore(turns,segments,segments,1);
 }
 public static CoreMagnetics forCore(int turns,int segments,double effectiveSegments,int minimumLanes){
  if(turns<=0||segments<1||segments>MAX_SEGMENTS||minimumLanes<1||minimumLanes>5
     ||!Double.isFinite(effectiveSegments)||effectiveSegments<segments/5.0-1e-9
     ||effectiveSegments>segments/(double)minimumLanes+1e-9)throw new IllegalArgumentException("invalid core geometry");
  double l=4*Math.PI*1e-7*1200*.004/(.12*effectiveSegments)*turns*turns;
  return new CoreMagnetics(l,turns*.004*minimumLanes*1.45,l*.035);
 }
}
