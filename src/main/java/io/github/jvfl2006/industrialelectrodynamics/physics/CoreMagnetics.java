package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Piecewise-linear anhysteretic magnetic curve, calibrated for the block game.
 * Flux linkage is volt-second, current is ampere; energy is integral i d(lambda).
 * No real steel grade or hysteresis fit is implied.
 */
public record CoreMagnetics(double inductance,double knee,double saturatedInductance){
 private static final double PATH_PER_CELL=.12,AREA_PER_LANE=.004;
 private static final double IRON_DENSITY=7870,IRON_SPECIFIC_HEAT=450;
 public CoreMagnetics{
  if(!Double.isFinite(inductance)||!Double.isFinite(knee)||!Double.isFinite(saturatedInductance)||inductance<=0||knee<=0||saturatedInductance<=0||saturatedInductance>inductance)throw new IllegalArgumentException();
 }
 public double current(double flux){
  double a=Math.abs(flux);double i=a<=knee?a/inductance:knee/inductance+(a-knee)/saturatedInductance;
  return Math.copySign(i,flux);
 }
 public double incremental(double flux){return Math.abs(flux)<knee?inductance:saturatedInductance;}
 public double energy(double flux){double x=Math.abs(flux);if(x<=knee)return x*x/(2*inductance);double d=x-knee;return knee*knee/(2*inductance)+knee/inductance*d+d*d/(2*saturatedInductance);}
 public static final int MAX_SEGMENTS=384,MAX_LANES=64,MAX_VOLUME_CELLS=2048;
 public static CoreMagnetics forCore(int turns,int segments){
  return forCore(turns,segments,segments,1);
 }
 public static CoreMagnetics forCore(int turns,int segments,double effectiveSegments,int minimumLanes){
  if(turns<=0||segments<1||segments>MAX_SEGMENTS||minimumLanes<1||minimumLanes>MAX_LANES
     ||!Double.isFinite(effectiveSegments)||effectiveSegments<segments/(double)MAX_LANES-1e-9
     ||effectiveSegments>segments/(double)minimumLanes+1e-9)throw new IllegalArgumentException("invalid core geometry");
  return normalizedPath(turns,effectiveSegments,minimumLanes);
 }
 public static CoreMagnetics forEquivalentPath(int turns,double reluctanceLength,double fluxAreaLanes){
  if(turns<=0||!Double.isFinite(reluctanceLength)||reluctanceLength<1.0/MAX_LANES||reluctanceLength>MAX_SEGMENTS
     ||!Double.isFinite(fluxAreaLanes)||fluxAreaLanes<1||fluxAreaLanes>MAX_LANES)throw new IllegalArgumentException("invalid equivalent core geometry");
  return normalizedPath(turns,reluctanceLength,fluxAreaLanes);
 }
 private static CoreMagnetics normalizedPath(int turns,double reluctanceLength,double fluxAreaLanes){
  double l=4*Math.PI*1e-7*1200*AREA_PER_LANE/(PATH_PER_CELL*reluctanceLength)*turns*turns;
  return new CoreMagnetics(l,turns*AREA_PER_LANE*fluxAreaLanes*1.45,l*.035);
 }
 /** Heat capacity from the same calibrated Minecraft geometry as the core equation. */
 public static double thermalCapacity(int magneticCells){
  if(magneticCells<1||magneticCells>MAX_VOLUME_CELLS)throw new IllegalArgumentException("invalid magnetic volume");
  return magneticCells*AREA_PER_LANE*PATH_PER_CELL*IRON_DENSITY*IRON_SPECIFIC_HEAT;
 }
}
