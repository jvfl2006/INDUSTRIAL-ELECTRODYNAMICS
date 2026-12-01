package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Common target scoring in game units. Lower is preferred. Never grants
 * permission to strike or generates energy; geometry and source budget remain
 * independent prerequisites. */
public final class DischargeRanking {
 private DischargeRanking(){}
 public static double score(double distance,double coupling,double returnQuality){
  if(!Double.isFinite(distance)||distance<.015||!Double.isFinite(coupling)||coupling<=0||!Double.isFinite(returnQuality)||returnQuality<=0)return Double.POSITIVE_INFINITY;
  return distance/(.5+.5*DischargeDynamics.clamp01(coupling))/(.55+.45*DischargeDynamics.clamp01(returnQuality));
 }
}
