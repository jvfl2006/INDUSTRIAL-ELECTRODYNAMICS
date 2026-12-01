package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Measurements over the same simulated time interval, not AC instantaneous power. */
public final class TeslaEnergyMeter {
 public record Reading(double seconds,double inputW,double arcW,double lossW,double reserveW,double residualW){}
 private double seconds,input,arc,loss,start;private boolean active;
 public Reading add(double dt,double inJ,double arcJ,double lossJ,double before,double after){
  if(!Double.isFinite(dt)||dt<=0||!Double.isFinite(inJ)||inJ<0||!Double.isFinite(arcJ)||arcJ<0||!Double.isFinite(lossJ)||lossJ<0||!Double.isFinite(before)||!Double.isFinite(after))return null;
  if(!active){start=before;active=true;}seconds+=dt;input+=inJ;arc+=arcJ;loss+=lossJ;
  if(seconds<1-1e-9)return null;double reserve=after-start;
  var result=new Reading(seconds,input/seconds,arc/seconds,loss/seconds,reserve/seconds,(input-arc-loss-reserve)/seconds);
  seconds=input=arc=loss=0;active=false;return result;
 }
}
