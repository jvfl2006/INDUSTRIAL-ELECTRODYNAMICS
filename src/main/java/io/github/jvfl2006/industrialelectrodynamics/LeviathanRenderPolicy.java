package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Locale;
/** Pure policy shared by both rendering backends. Distances are squared game blocks. */
final class LeviathanRenderPolicy {
 enum Quality { HIGH, BALANCED, FAST }
 static final Quality QUALITY=parse(System.getProperty("ied.leviathan.renderQuality","balanced"));
 static Quality parse(String name){
  try{return Quality.valueOf(name.trim().toUpperCase(Locale.ROOT));}catch(IllegalArgumentException ex){return Quality.BALANCED;}
 }
 static int exterior(double distance,Quality quality){
  double near=quality==Quality.FAST?12:24,far=quality==Quality.FAST?36:58;
  return distance<near*near?0:distance<far*far?1:2;
 }
 static int interior(double distance,boolean all,boolean compatibility,Quality quality){
  int exterior=exterior(distance,quality);
  if(quality==Quality.HIGH&&!compatibility)return exterior;
  if(all){
   double near=compatibility||quality==Quality.FAST?8:16;
   double far=compatibility||quality==Quality.FAST?24:40;
   return Math.max(exterior,distance<near*near?0:distance<far*far?1:2);
  }
  return exterior;
 }
 static int batchId(String name){
  int visibility=name.startsWith("inside_")?1:name.startsWith("cover_")?2:0;
  int transform=name.startsWith("rotating_")||name.startsWith("inside_rotating_")?1:name.startsWith("valve_stem")?2:0;
  return visibility+4*transform;
 }
 static boolean visible(int batch,boolean cut,boolean maintenance){
  int visibility=batch&3;return !(visibility==1&&!cut||visibility==2&&cut&&!maintenance);
 }
}
