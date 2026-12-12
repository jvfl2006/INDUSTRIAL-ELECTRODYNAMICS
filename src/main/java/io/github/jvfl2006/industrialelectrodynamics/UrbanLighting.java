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
 /** Only recognized legacy fixed profiles are migrated; unrelated/corrupt values still fail normal validation. */
 static double migrateResistance(LabKind k,double saved){
  if(!k.luminaire())return saved;
  double oldWatts=switch(k){
   case URBAN_STREET_LED -> 100;
   case URBAN_STREET_SODIUM -> 150;
   case URBAN_FLOODLIGHT -> 400;
   case URBAN_HIGH_BAY -> 200;
   case URBAN_CEILING_LED -> 24;
   case URBAN_TUBE_LIGHT -> 72;
   default -> throw new IllegalArgumentException("Not a luminaire");
  };
  double old=k.resistor.volts()*k.resistor.volts()/oldWatts;
  if(Double.isFinite(saved)&&Math.abs(saved-old)<=1e-9*Math.max(1,old))return k.resistor.defaultOhms();
  return saved;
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
 static int target(LabKind k,double watts,double vrms,boolean measured,boolean failed){
  if(!measured||failed||!Double.isFinite(vrms)||vrms<0)return 0;
  double nominal=k.resistor.volts(),ratio=vrms/nominal;
  // Effective ignition/dropout behavior, without claiming a real electronic ballast.
  double threshold=k==LabKind.URBAN_STREET_SODIUM?.75:k==LabKind.URBAN_TUBE_LIGHT?.55:.35;
  if(ratio<threshold)return 0;
  return light(watts,k.resistor.watts(),maximum(k),true);
 }
 static double warm(LabKind k,double old,int target,double dt){
  if(target<=0)return 0;
  double tau=k==LabKind.URBAN_STREET_SODIUM?4:k==LabKind.URBAN_TUBE_LIGHT?.5:.06;
  return Math.max(0,Math.min(15,old+(target-old)*(-Math.expm1(-Math.max(0,dt)/tau))));
 }
 static int stable(int previous,double desired){
  if(desired<=0)return 0;
  int next=(int)Math.round(desired);
  return Math.abs(desired-previous)<.68?previous:Math.max(0,Math.min(15,next));
 }
}
