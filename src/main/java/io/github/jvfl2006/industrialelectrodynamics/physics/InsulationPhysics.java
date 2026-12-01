package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Fictional game insulation degradation. */
public final class InsulationPhysics {
 private InsulationPhysics(){}
 public static double condition(double wear){return 1-.8*Math.max(0,Math.min(1,Double.isFinite(wear)?wear:0));}
 public static double coronaResistance(double v,double rating,boolean wet,double wear){return GridProtection.coronaResistance(v,rating*condition(wear),wet);}
 public static double advanceWear(double wear,double joules,double rating){double w=Double.isFinite(wear)?Math.max(0,Math.min(1,wear)):0;return Double.isFinite(joules)&&joules>0&&Double.isFinite(rating)&&rating>0?Math.min(1,w+joules/Math.max(1e6,rating*100)):w;}
}
