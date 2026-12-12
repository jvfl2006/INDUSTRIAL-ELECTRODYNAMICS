package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Locale;
/** Pure policy shared by both rendering backends. Distances are squared game blocks. */
final class LeviathanRenderPolicy {
 enum Quality { HIGH, BALANCED, FAST }
 static Quality quality(){return LeviathanClientQuality.get();}
 static Quality parse(String name){
  try{return Quality.valueOf(name.trim().toUpperCase(Locale.ROOT));}catch(IllegalArgumentException ex){return Quality.BALANCED;}
 }
 // Match angular screen size at 1080p / 70 degrees; clamp unusual windows and zoom.
 static double screenDistance(double squared,int height,double fov){
  if(!Double.isFinite(squared)||squared<0)return Double.MAX_VALUE;
  double scale=Math.max(.65,Math.min(2.5,Math.max(1,height)/1080.0*Math.tan(Math.toRadians(35))/Math.tan(Math.toRadians(Math.max(30,Math.min(110,fov))/2))));
  return squared/(scale*scale);
 }
 private static int tier(double d,double a,double b,double c,double e){
  return d<a*a?0:d<b*b?1:d<c*c?2:d<e*e?3:4;
 }
 static int exterior(double distance,Quality quality){
  return quality==Quality.FAST?tier(distance,12,36,64,96):tier(distance,24,58,90,120);
 }
 static int interior(double distance,boolean all,boolean compatibility,Quality quality){
  int exterior=exterior(distance,quality);
  if(quality==Quality.HIGH&&!compatibility)return exterior;
  if(all)return Math.max(exterior,compatibility||quality==Quality.FAST?tier(distance,8,24,48,72):tier(distance,16,40,64,96));
  return exterior;
 }
 // Dead band prevents repeated switching at a threshold while the player walks.
 static int stable(int previous,int target,int nearer,int farther){
  if(previous<0||previous>4)return target;
  if(target>previous&&nearer<=previous)return previous;
  if(target<previous&&farther>=previous)return previous;
  return target;
 }
 static int batchId(String name){
  int visibility=name.startsWith("inside_")?1:name.startsWith("cover_")?2:0;
  int transform=name.startsWith("rotating_")||name.startsWith("inside_rotating_")?1:name.startsWith("valve_stem")?2:0;
  int variant=name.equals("inside_rotating_blades")?16:name.equals("inside_rotating_sweep")?32:0;
  return visibility+4*transform+variant;
 }
 static boolean swept(boolean previous,double rpm,Quality quality,boolean maintenance){
  return quality!=Quality.HIGH&&!maintenance&&Double.isFinite(rpm)&&rpm>=(previous?360:480);
 }
 static boolean variantVisible(int batch,boolean sweep){
  return (batch&16)==0||!sweep;
 }
 static boolean renderVariant(int batch,boolean sweep){
  return variantVisible(batch,sweep)&&((batch&32)==0||sweep);
 }
 static boolean visible(int batch,boolean cut,boolean maintenance){
  int visibility=batch&3;return !(visibility==1&&!cut||visibility==2&&cut&&!maintenance);
 }
}
