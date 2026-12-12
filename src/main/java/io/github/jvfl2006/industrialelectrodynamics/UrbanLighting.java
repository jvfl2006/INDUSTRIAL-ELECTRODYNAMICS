package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.ResistorPhysics;
/** Game-scale passive equivalent of a luminaire driver. No independent energy source.
 * Brightness is a projection of committed real power, not a new solver. */
final class UrbanLighting {
 private UrbanLighting(){}
 static ResistorPhysics.Profile load(double v,double w){
  double r=v*v/w;
  return new ResistorPhysics.Profile(r,r,r,w,v,w/v,Math.max(180,w*4),35,145,0,"Luminaire");
 }
 static int maximum(LabKind k){return switch(k){
 case URBAN_STREET_LED -> 15;
 case URBAN_STREET_SODIUM -> 15;
 case URBAN_FLOODLIGHT -> 15;
 case URBAN_HIGH_BAY -> 15;
 case URBAN_CEILING_LED -> 13;
 case URBAN_TUBE_LIGHT -> 14;
 default -> 0;};}
 static int kelvin(LabKind k){return switch(k){
 case URBAN_STREET_LED -> 4000;
 case URBAN_STREET_SODIUM -> 2200;
 case URBAN_FLOODLIGHT -> 5000;
 case URBAN_HIGH_BAY -> 4500;
 case URBAN_CEILING_LED -> 4000;
 case URBAN_TUBE_LIGHT -> 4100;
 default -> 0;};}
 static int light(double measuredW,double ratedW,int max,boolean available){
  if(!available||!Double.isFinite(measuredW)||!Double.isFinite(ratedW)||ratedW<=0||measuredW<ratedW*.015)return 0;
  double ratio=Math.max(0,Math.min(1,measuredW/ratedW));
  return Math.max(0,Math.min(max,(int)Math.round(max*Math.sqrt(ratio))));
 }
 static int stable(int previous,int desired){return previous==desired?previous:desired;}
}
