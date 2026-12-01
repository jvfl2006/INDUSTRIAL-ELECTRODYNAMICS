package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Fictional gameplay qualities; not biological or real PPE ratings. */
public final class ExposureProfile {
 private ExposureProfile(){}
 public record Gear(double hands,double feet,double thermal,double continuity,boolean wet){
  public Gear{hands=DischargeDynamics.clamp01(hands);feet=DischargeDynamics.clamp01(feet);thermal=DischargeDynamics.clamp01(thermal);continuity=DischargeDynamics.clamp01(continuity);}
 }
 public static double insulation(Gear g,boolean earth,ContactPhysics.Path path){return (path==ContactPhysics.Path.STEP||earth?g.feet():g.hands())*(g.wet()?.72:1);}
 public static double resistance(Gear g,boolean earth,ContactPhysics.Path path,double coupling){
  double bare=ContactPhysics.bodyResistance(earth,path,new ContactPhysics.Gear(false,false,g.wet(),0),coupling);
  double q=insulation(g,earth,path);return Math.min(GridProtection.OPEN_R,bare*(1+999*q*q));
 }
 public static double bodyShare(double j,Gear g,boolean earth,ContactPhysics.Path path){double q=insulation(g,earth,path);return Double.isFinite(j)&&j>0?j*.45*(1-.995*q*q):0;}
 public static double arcFactor(Gear g,boolean rfDirect){return (1-.90*g.thermal())*(rfDirect?1-.88*g.continuity():1);}
 public static double nativeFactor(Gear g){return Math.max(.06,(1-.55*g.hands())*(1-.55*g.feet())*(1-.5*g.continuity())*(g.wet()?1.35:1));}
}
