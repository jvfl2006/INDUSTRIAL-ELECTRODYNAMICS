package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Shared game-scale discharge primitives. Constants are gameplay calibration,
 * not real air breakdown, PPE, medical or high-voltage design data. */
public final class DischargeDynamics {
 private DischargeDynamics(){}
 /** Game-scale field gradient; independent of the nameplate of either electrode.
  * RF adapters use a dimensionless field, conventional adapters use solved volts. */
 public static final double GAME_AIR_FIELD=500000;
 public static final double RAIN_AIR_FIELD=100000;
 public static double airInception(double distance,boolean wet,double condition){
  return (wet?RAIN_AIR_FIELD:GAME_AIR_FIELD)*Math.max(.001,distance)*Math.max(.35,clamp01(condition));
 }
 public static double holdingVoltage(double distance,boolean wet,double ion,boolean enclosed){
  return 15+2000*Math.max(0,distance)*(wet?.8:1)*(1-.30*clamp01(ion))*(enclosed?1.5:1);
 }
 public static boolean canHold(double voltage,double current,double distance,boolean wet,double ion,boolean enclosed){
  return Double.isFinite(voltage)&&Double.isFinite(current)&&Math.abs(current)>=.05&&Math.abs(voltage)>=holdingVoltage(distance,wet,ion,enclosed);
 }
 public static double airReach(double volts,boolean wet){return Double.isFinite(volts)?Math.min(6,Math.abs(volts)/((wet?RAIN_AIR_FIELD:GAME_AIR_FIELD)*.35)):0;}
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
