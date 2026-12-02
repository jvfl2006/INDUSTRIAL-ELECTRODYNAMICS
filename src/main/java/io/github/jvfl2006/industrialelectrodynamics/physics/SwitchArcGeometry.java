package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Shared metre-scale two-blade kinematics. Renderer and solver use the same angle. */
public final class SwitchArcGeometry {
 private SwitchArcGeometry(){}
 public static double gap(double hingeDistanceMetres,double fraction,boolean twoBlades){
  double angle=Math.toRadians(MotionProfile.bladeAngle(fraction));
  if(twoBlades)return Math.max(.001,hingeDistanceMetres*(1-Math.cos(angle)));
  return Math.max(.001,2*hingeDistanceMetres*Math.sin(angle*.5));
 }
}
