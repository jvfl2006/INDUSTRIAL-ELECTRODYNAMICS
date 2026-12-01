package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Dimensionless game soil field. Reflected impedance uses coupling squared;
 * this approximation creates no additional source. Not a grounding calculation. */
public final class GroundField {
 private GroundField(){}
 public static double potentialFraction(double distance,double spread){return Double.isFinite(distance)&&Double.isFinite(spread)&&spread>0?1/(1+Math.max(0,distance)/spread):0;}
 public static double stepCoupling(double a,double b,double spread,boolean mesh){return Math.min(1,Math.abs(potentialFraction(a,spread)-potentialFraction(b,spread))*(mesh?.08:1));}
 public static double stepVoltage(double groundRise,double coupling){return Double.isFinite(groundRise)&&Double.isFinite(coupling)?groundRise*Math.max(0,Math.min(1,coupling)):0;}
}
