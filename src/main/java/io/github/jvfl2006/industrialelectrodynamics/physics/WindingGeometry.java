package io.github.jvfl2006.industrialelectrodynamics.physics;
public final class WindingGeometry {
 public static final int CAPACITY_PER_SECTION=400,MAX_TURNS=CoreMagnetics.MAX_SEGMENTS*CAPACITY_PER_SECTION;
 private static final double SUPERVISOR_TURN_LENGTH=.4,SUPERVISOR_CONDUCTOR_AREA=6e-6;
 private WindingGeometry(){}
 public static int capacity(int sections){return Math.min(CoreMagnetics.MAX_SEGMENTS,Math.max(0,sections))*CAPACITY_PER_SECTION;}
 public static int sectionTurns(int total,int sections,int index){
   if(sections<1||index<0||index>=sections||total<0||total>capacity(sections))throw new IllegalArgumentException();
   return total/sections+(index<total%sections?1:0);
 }
 public static int bands(int turns){return Math.min(24,Math.max(3,3+(int)Math.round(21*Math.min(400,Math.max(0,turns))/400.0)));}
 public static double radius(int turns){return 4.9+2.1*Math.sqrt(Math.min(400,Math.max(0,turns))/400.0);}
 public static double supervisorCopperLength(int turns,int sections,int[] lanes){
   if(sections<1||sections>CoreMagnetics.MAX_SEGMENTS||turns<1||turns>capacity(sections))throw new IllegalArgumentException("invalid winding length dimensions");
   if(lanes.length==0)return turns*SUPERVISOR_TURN_LENGTH;
   if(lanes.length!=sections)throw new IllegalArgumentException("invalid winding cross-section count");
   double length=0;
   for(int i=0;i<sections;i++){
     int laneCount=lanes[i];
     if(laneCount<1||laneCount>5)throw new IllegalArgumentException("invalid winding cross-section");
     // Similar virtual cross-sections have perimeter proportional to the
     // square root of their area. Count turns on each assembled section.
     length+=sectionTurns(turns,sections,i)*SUPERVISOR_TURN_LENGTH*Math.sqrt(laneCount);
   }
   return length;
 }
 public static double supervisorResistance(double length){return 1.72e-8*length/SUPERVISOR_CONDUCTOR_AREA;}
 public static double supervisorThermalCapacity(double length){
   var copper=CableProfile.Material.COPPER;
   return length*SUPERVISOR_CONDUCTOR_AREA*copper.density*copper.specificHeat;
 }
}
