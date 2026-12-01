package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Game mechanism travel, not a real switchgear timing specification.
 * All physical dimensions are model units; geometry can be reused in a large assembly.
 */
public final class MotionProfile{
 public static final int STEPS=20;
 public static final double BLADE_LENGTH=10,PIVOT_X=3,PIVOT_Y=13.65,PIVOT_Z=8,OPEN_ANGLE=65;
 private MotionProfile(){}
 public static double clamp(double x){return Math.max(0,Math.min(1,x));}
 public static int advance(int frame,boolean close,int speed){
   int goal=close?STEPS:0;return frame<goal?Math.min(goal,frame+speed):Math.max(goal,frame-speed);
 }
 public static boolean contactClosed(int frame,boolean command){return command&&frame>=STEPS;}
 public static double bladeAngle(double fraction){return OPEN_ANGLE*(1-clamp(fraction));}
 public record Point(double x,double y,double z){}
 public static Point bladeTip(double fraction){
   double a=Math.toRadians(bladeAngle(fraction));
   return new Point(PIVOT_X+BLADE_LENGTH*Math.cos(a),PIVOT_Y+BLADE_LENGTH*Math.sin(a),PIVOT_Z);
 }
 public static double lerp(double a,double b,double t){return a+(b-a)*clamp(t);}
}
