package io.github.jvfl2006.industrialelectrodynamics.physics;
/** RF envelope adapter, not a carrier-frequency voltage source. Dimensionless
 * field index and reach are calibrated only to Minecraft world units.
 * All requests must be debited by the existing TeslaResonator before emission. */
public final class RFDischarge {
 public enum Mode { IDLE, CHARGING, CORONA, STREAMER, ARC }
 public static final double MAX_REACH=6;
 private Mode mode=Mode.IDLE;private double ion,age,quiet;
 private Object channelKey;
 public Mode mode(){return mode;}public double ionization(){return ion;}
 public double age(){return age;}
 public static double field(double storedJ){
  return Double.isFinite(storedJ)&&storedJ>0?Math.min(12,3*Math.sqrt(storedJ/1600)):0;
 }
 public static double reach(double field,boolean wet){
  if(!Double.isFinite(field)||field<=0)return 0;
  return Math.min(MAX_REACH,field/(wet?.55:1));
 }
 public boolean canStart(double field,double distance,boolean wet){
  return distance>=.015&&distance<=MAX_REACH&&DischargeDynamics.canStrike(field,DischargeDynamics.inception(1,distance,wet,1));
 }
 public boolean canHold(double field,double distance,boolean wet,Object key){
  if(distance<.015||distance>MAX_REACH)return false;
  double factor=mode==Mode.ARC&&java.util.Objects.equals(channelKey,key)?1-.35*ion:1;
  return DischargeDynamics.canStrike(field,DischargeDynamics.inception(1,distance,wet,factor));
 }
 public static Mode freeMode(double field){
  return field>=1.0?Mode.STREAMER:field>=.50?Mode.CORONA:Mode.CHARGING;
 }
 public static double freeLength(double field,Mode m){
  if(m==Mode.CORONA)return .10;
  return m==Mode.STREAMER?Math.min(1.5,.12+.22*field):0;
 }
 public void select(Mode next,Object key){
  if(next!=mode||!java.util.Objects.equals(key,channelKey)){
   ion=0;age=quiet=0;channelKey=key;
  }
  mode=next;
 }
 /** Account only energy actually delivered during the previous tick.
  * This memory cannot create energy or bypass the source budget. */
 public void observe(double deliveredJ,double dt){
  if(!Double.isFinite(dt)||dt<=0)return;
  if(mode==Mode.IDLE||mode==Mode.CHARGING){ion=DischargeDynamics.cool(ion,dt,.20);return;}
  age+=dt;double drive=DischargeDynamics.channelDrive(deliveredJ,dt);
  ion=DischargeDynamics.ionize(ion,drive,dt,.20);
  quiet=drive<.005?quiet+dt:0;
  if(quiet>=.20){ion=0;age=0;}
 }
 public double demandW(double inputLimitW,double field,double distance,boolean wet,double coupling){
  if(!Double.isFinite(inputLimitW)||inputLimitW<=0||!Double.isFinite(field)||field<=0)return 0;
  if(mode==Mode.CORONA)return inputLimitW*.008*DischargeDynamics.clamp01(field/.5);
  if(mode==Mode.STREAMER)return inputLimitW*.035*DischargeDynamics.clamp01(field);
  if(mode!=Mode.ARC)return 0;
  double threshold=DischargeDynamics.inception(1,distance,wet,1);
  double margin=DischargeDynamics.clamp01(field/threshold-.65);
  return inputLimitW*.65*DischargeDynamics.clamp01(coupling)*(.25+.75*margin)*(.75+.25*ion);
 }
}
