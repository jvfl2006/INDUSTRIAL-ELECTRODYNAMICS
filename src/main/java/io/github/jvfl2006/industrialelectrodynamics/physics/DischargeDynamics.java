package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Shared game-scale discharge primitives. Constants are gameplay calibration,
 * not real air breakdown, PPE, medical or high-voltage design data. */
public final class DischargeDynamics {
 private DischargeDynamics(){}
 public static double clamp01(double x){return Double.isFinite(x)?Math.max(0,Math.min(1,x)):0;}
 public static double inception(double rating,double length,boolean wet,double condition){
  return rating*Math.max(.25,length)*(wet?.55:1)*condition;
 }
 public static boolean canStrike(double drive,double threshold){return Double.isFinite(drive)&&Double.isFinite(threshold)&&threshold>0&&Math.abs(drive)>threshold;}
 public static double cool(double ion,double dt,double cooling){return clamp01(ion)*Math.exp(-Math.max(0,dt)/cooling);}
 public static double ionize(double ion,double drive,double dt,double cooling){
  return clamp01(cool(ion,dt,cooling)+clamp01(drive)*(-Math.expm1(-dt/.008)));
 }
 public static double channelDrive(double joules,double dt){
  return Double.isFinite(joules)&&Double.isFinite(dt)&&dt>0?clamp01(joules/Math.max(1,1000*dt)):0;
 }
}
