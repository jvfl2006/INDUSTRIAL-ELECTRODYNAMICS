package io.github.jvfl2006.industrialelectrodynamics.physics;
public final class WindingGeometry {
 public static final int CAPACITY_PER_SECTION=400,MAX_WINDING_CELLS=CoreMagnetics.MAX_VOLUME_CELLS,MAX_TURNS=MAX_WINDING_CELLS*CAPACITY_PER_SECTION;
 private static final double SUPERVISOR_TURN_LENGTH=.4,SUPERVISOR_CONDUCTOR_AREA=6e-6;
 // Approximate mean turn around a 0.5 m square core, allowing 62.5 mm
 // radial clearance from the core surface to the mean conductor path.
 public static final double METRIC_MEAN_TURN_LENGTH=2.5;
 private WindingGeometry(){}
 public static double volumeCopperLength(int turns,int sections,int[] lanes,int[] cells,boolean metric){
   double length=volumeCopperLength(turns,sections,lanes,cells);
   return metric?length*(METRIC_MEAN_TURN_LENGTH/SUPERVISOR_TURN_LENGTH):length;
 }
 public static int capacity(int sections){return Math.min(CoreMagnetics.MAX_SEGMENTS,Math.max(0,sections))*CAPACITY_PER_SECTION;}
 /** Minecraft capacity from occupied winding blocks, not core reinforcement. */
 public static int volumeCapacity(int sections,int[] cells){
   if(sections<1||sections>CoreMagnetics.MAX_SEGMENTS)throw new IllegalArgumentException("invalid sections");
   if(cells.length==0)return capacity(sections);
   if(cells.length!=sections)throw new IllegalArgumentException("invalid winding volume");
   long sum=0;for(int n:cells){if(n<1||n>MAX_WINDING_CELLS)throw new IllegalArgumentException("invalid winding cells");sum+=n;}
   if(sum>MAX_WINDING_CELLS)throw new IllegalArgumentException("winding volume exceeds game budget");
   return (int)sum*CAPACITY_PER_SECTION;
 }
 public static int volumeSectionTurns(int turns,int sections,int[] cells,int index){
   int cap=volumeCapacity(sections,cells);
   if(index<0||index>=sections||turns<0||turns>cap)throw new IllegalArgumentException("invalid winding turns");
   if(cells.length==0)return sectionTurns(turns,sections,index);
   long before=0;for(int i=0;i<index;i++)before+=cells[i];
   long total=cap/CAPACITY_PER_SECTION;
   return (int)((turns*(before+cells[index])+total-1)/total-(turns*before+total-1)/total);
 }
 public static double volumeCopperLength(int turns,int sections,int[] lanes,int[] cells){
   if(cells.length==0)return supervisorCopperLength(turns,sections,lanes);
   if(turns<1||turns>volumeCapacity(sections,cells)||lanes.length!=sections)throw new IllegalArgumentException("invalid volume geometry");
   double length=0;
   for(int i=0;i<sections;i++){
     if(lanes[i]<1||lanes[i]>CoreMagnetics.MAX_LANES)throw new IllegalArgumentException("invalid winding cross-section");
     length+=volumeSectionTurns(turns,sections,cells,i)*SUPERVISOR_TURN_LENGTH*Math.sqrt(lanes[i]+cells[i]-1);
   }
   return length;
 }
 public static int sectionTurns(int total,int sections,int index){
   if(sections<1||index<0||index>=sections||total<0||total>capacity(sections))throw new IllegalArgumentException();
   return total/sections+(index<total%sections?1:0);
 }
 /** Uniform visual fill per occupied cell, independent of the total volume.
  * All sections of one connected winding therefore use the same band pitch. */
 public static int visualCellTurns(int turns,int sections,int[] cells){
    int cap=volumeCapacity(sections,cells);
    if(turns<0||turns>cap)throw new IllegalArgumentException("invalid visual turns");
    return (int)Math.round((double)turns*CAPACITY_PER_SECTION/cap);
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
     if(laneCount<1||laneCount>CoreMagnetics.MAX_LANES)throw new IllegalArgumentException("invalid winding cross-section");
     // Similar virtual cross-sections have perimeter proportional to the
     // square root of their area. Count turns on each assembled section.
     length+=sectionTurns(turns,sections,i)*SUPERVISOR_TURN_LENGTH*Math.sqrt(laneCount);
   }
   return length;
 }
 public static double supervisorResistance(double length){return supervisorResistance(length,6);}
 public static double supervisorResistance(double length,double areaMm2){return 1.72e-8*length/(areaMm2*1e-6);}
 public static double maxCopperAreaMm2(double length,int cells,boolean metric){
  if(!Double.isFinite(length)||length<=0||cells<1)throw new IllegalArgumentException("invalid winding volume");
  // 20% of the gross winding cells reserved for copper; remaining volume is core, insulation and clearance.
  return metric?Math.min(2500,Math.max(6,.20*cells/length*1e6)):6;
 }
 public static double windingAreaMm2(double requested,double length,int cells,boolean metric){
  if(!Double.isFinite(requested)||requested<6||requested>maxCopperAreaMm2(length,cells,metric)+1e-9)throw new IllegalArgumentException("Conductor does not fit winding volume");
  return requested;
 }
 public static double supervisorThermalCapacity(double length){return supervisorThermalCapacity(length,6);}
 public static double supervisorThermalCapacity(double length,double areaMm2){
   var copper=CableProfile.Material.COPPER;
   return length*areaMm2*1e-6*copper.density*copper.specificHeat;
 }
}
