package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Lumped pi-section of a four-conductor game line.
 * Parameters per meter are configurable and deliberately exclude mutual impedance.
 * Cascading sections approximates distributed behavior; no propagation-delay claim.
 */
public record LineParameters(double length,double resistancePerM,double inductancePerM,double capacitancePerM){
 public static final LineParameters DEFAULT=new LineParameters(100,.00012,1e-6,1e-11);
 public LineParameters{
  if(!Double.isFinite(length)||length<1||length>5000)throw new IllegalArgumentException("Line length must be 1-5000 m");
  if(!Double.isFinite(resistancePerM)||resistancePerM<1e-6||resistancePerM>.1)throw new IllegalArgumentException("Line R must be 1e-6 to 0.1 ohm/m");
  if(!Double.isFinite(inductancePerM)||inductancePerM<1e-8||inductancePerM>1e-3)throw new IllegalArgumentException("Line L must be 1e-8 to 1e-3 H/m");
  if(!Double.isFinite(capacitancePerM)||capacitancePerM<1e-13||capacitancePerM>1e-7)throw new IllegalArgumentException("Line C must be 1e-13 to 1e-7 F/m");
 }
 public double resistance(){return resistancePerM*length;}
 public double inductance(){return inductancePerM*length;}
 public double endCapacitance(){return capacitancePerM*length*.5;}
 public double copperLoss(double rms){return rms*rms*resistance();}
 public static double phaseOffset(int phase){if(phase<0||phase>2)throw new IllegalArgumentException();return -phase*2*Math.PI/3;}
}
