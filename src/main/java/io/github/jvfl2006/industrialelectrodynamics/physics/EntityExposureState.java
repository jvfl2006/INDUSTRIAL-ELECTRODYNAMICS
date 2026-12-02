package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Stateful fictional game feedback in normalized gameplay points, not
 * human temperature, injury probability, physiological or safety data.
 * Inputs are separate game-effect scores, not extra electrical energy. */
public final class EntityExposureState {
 public record Feedback(double electrical,double thermal,float damage,int slowTicks,int slowLevel,boolean sparks,boolean smoke){}
 private double electrical,thermal,pendingElectrical,pendingThermal;
 private static double score(double x){return Double.isFinite(x)?Math.max(0,Math.min(40,x)):0;}
 public void add(double electricPoints,double heatPoints){
  pendingElectrical=Math.min(80,pendingElectrical+score(electricPoints));
  pendingThermal=Math.min(80,pendingThermal+score(heatPoints));
 }
 public Feedback tick(boolean deliver){
  double e=pendingElectrical,h=pendingThermal;pendingElectrical=pendingThermal=0;
  electrical=Math.min(100,electrical*.83+e);
  thermal=Math.min(100,thermal*.96+h);
  boolean active=e+h>0;
  // Only newly received game effects can cause damage; old state affects feedback.
  float damage=deliver&&active?(float)Math.min(40,e+h):0;
  int duration=electrical>=16?20:electrical>=4?10:0;
  return new Feedback(electrical,thermal,damage,duration,electrical>=35?1:0,active&&electrical>=4,thermal>=12);
 }
 public boolean idle(){return electrical<.01&&thermal<.01&&pendingElectrical==0&&pendingThermal==0;}
}
