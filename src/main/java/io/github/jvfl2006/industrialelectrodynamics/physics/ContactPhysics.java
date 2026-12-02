package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Fictional gameplay contact and PPE rules. Not a human injury or safety calculator. */
public final class ContactPhysics {
 private ContactPhysics(){}
 public enum Path { HAND_HAND,HAND_GROUND,STEP }
 public record Gear(boolean gloves,boolean boots,boolean wet,double continuity){public Gear{continuity=Double.isFinite(continuity)?Math.max(0,Math.min(1,continuity)):0;}}
 public static boolean insulated(boolean earth,Path path,Gear g){return path==Path.STEP?g.boots():earth?g.boots():g.gloves();}
 public static double bodyResistance(boolean earth,Path path,Gear g,double coupling){
  double base=insulated(earth,path,g)?2e7:(earth?750:650)*(g.wet()?.45:1);
  return Math.min(GridProtection.OPEN_R,base/Math.max(1e-8,coupling*coupling));
 }
 public static double suitResistance(Gear g,double coupling){return g.continuity()<=0?GridProtection.OPEN_R:Math.min(GridProtection.OPEN_R,2/Math.max(1e-8,g.continuity()*g.continuity()*coupling*coupling));}
 public static double bodyShare(double joules,boolean insulated){return Math.max(0,joules)*(insulated?.0001:.45);}
 public static float damage(double bodyJ,double hz,boolean wet,Path path){return GridProtection.gameDamage((Double.isFinite(hz)?GridProtection.gameExposure(bodyJ,hz,wet):Math.max(0,bodyJ)*(wet?1.4:1))*(path==Path.STEP?.35:path==Path.HAND_HAND?1.15:1),false);}
 public static double flashShare(double distanceSquared){return Double.isFinite(distanceSquared)?1/(1+4*Math.max(0,distanceSquared)):0;}
}
