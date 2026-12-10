package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Deliberately abstract GAME protection and arc rules. Not a real safety calculator.
 * All dissipated energy comes from passive branches; no damage from nominal voltage alone.
 */
public final class GridProtection {
 private GridProtection(){}
 public static final double OPEN_R=1e9;
 public record Step(double stress,boolean trip){}
 public static Step overload(double prior,double current,double rating,double dt){
   if(!Double.isFinite(current)||!Double.isFinite(dt)||dt<=0||rating<=0)return new Step(0,false);
   double x=Math.abs(current)/rating;
   double s=Math.max(0,Math.min(100,prior+(x*x-1)*dt));
   return new Step(s,s>=0.3||x>=8);
 }
 public static double dissipated(double v,double i,double dt){
   if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0)throw new ArithmeticException("invalid dissipation sample");
   double e=v*i*dt;if(!Double.isFinite(e))throw new ArithmeticException("nonfinite dissipation");return Math.max(0,e);
 }
 public static double arcResistance(double initial,double elapsed,boolean enclosed){
   return Math.max(0.01,Math.min(1e6,initial*(1+elapsed*(enclosed?100:8))));
 }
 public static boolean extinguish(double age,double i,double oldI,double v,double rating,boolean enclosed){
   boolean zero=Math.signum(i)!=Math.signum(oldI)||Math.abs(i)<0.05;
   return age>0.008&&((zero&&(enclosed||Math.abs(v)<rating*.3))||age>(enclosed?.12:1.2));
 }
 /** Fictional wetness and frequency response; not a medical or safety curve. */
 public static double gameExposure(double energy,double hz,boolean wet){
   if(!Double.isFinite(energy)||energy<=0)return 0;
   double f=Double.isFinite(hz)?Math.max(0,hz):0;
   return energy*(wet?1.4:1)*(f<1?.8:1+.35*Math.exp(-Math.pow((f-60)/45,2)));
 }
 public static double coronaResistance(double v,double insulation,boolean rain){
   double ratio=Math.abs(v)/(insulation*(rain?.72:1));if(!Double.isFinite(ratio)||ratio<=.78)return OPEN_R;
   return Math.max(2000,Math.min(OPEN_R,2e7/Math.pow(Math.max(.02,ratio-.78),2)));
 }
 public static boolean flashover(double v,double insulation,double blocks,boolean wet){return DischargeDynamics.canStrike(v,DischargeDynamics.airInception(blocks,wet,1));}
 /** Fictional game damage scale, intentionally not calibrated to human injury thresholds. */
 public static float gameDamage(double joules,boolean protectedContact){
   if(!Double.isFinite(joules)||joules<=0)return 0;
   return (float)Math.min(40,Math.log1p(joules)*(protectedContact?.08:1.6));
 }
}
