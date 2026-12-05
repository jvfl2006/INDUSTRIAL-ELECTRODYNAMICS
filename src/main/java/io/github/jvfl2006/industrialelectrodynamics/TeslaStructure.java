package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import java.util.*;
/** Bounded orientation-independent discovery. Nearest complete base wins;
 * equal-distance ambiguity is rejected. One nearest controller owns a base.
 * No chunk loading, no fixed facing, no automatic construction. */
final class TeslaStructure {
 static final int RANGE=8, VERTICAL=2;
 record Layout(BlockPos center,int radius,int secondary){
  BlockPos top(){return center.above(secondary+1);}
  List<BlockPos> primary(){
   var out=new ArrayList<BlockPos>(8*radius);
   for(int x=-radius;x<radius;x++)out.add(center.offset(x,0,-radius));
   for(int z=-radius;z<radius;z++)out.add(center.offset(radius,0,z));
   for(int x=radius;x>-radius;x--)out.add(center.offset(x,0,radius));
   for(int z=radius;z>-radius;z--)out.add(center.offset(-radius,0,z));
   return out;
  }
 }
 record Scan(Layout layout,String reason){}
 private static boolean role(Level l,BlockPos p,TeslaModuleBlock.Role role){var s=NativeLoadedWorld.state(l,p);return s!=null&&s.getBlock() instanceof TeslaModuleBlock b&&b.role==role;}
 static boolean valid(Level l,Layout a){
  if(!role(l,a.center(),TeslaModuleBlock.Role.BASE)||!role(l,a.top(),TeslaModuleBlock.Role.TOP))return false;
  for(int j=1;j<=a.secondary();j++)if(!role(l,a.center().above(j),TeslaModuleBlock.Role.SECONDARY))return false;
  for(var p:a.primary()){
   if(!role(l,p,TeslaModuleBlock.Role.PRIMARY))return false;
   int count=0;for(Direction d:Direction.Plane.HORIZONTAL){var q=p.relative(d);if(!l.hasChunkAt(q))return false;if(role(l,q,TeslaModuleBlock.Role.PRIMARY))count++;}
   if(count!=2)return false;
  }
  return true;
 }
 private static int distance(BlockPos a,BlockPos b){int x=a.getX()-b.getX(),y=a.getY()-b.getY(),z=a.getZ()-b.getZ();return x*x+y*y+z*z;}
 private static boolean within(BlockPos a,BlockPos b){int x=a.getX()-b.getX(),z=a.getZ()-b.getZ();return x*x+z*z<=RANGE*RANGE&&Math.abs(a.getY()-b.getY())<=VERTICAL;}
 static BlockPos owner(Level l,BlockPos center){
  BlockPos best=null;int dBest=Integer.MAX_VALUE;boolean tied=false;
  for(var p:BlockPos.betweenClosed(center.offset(-RANGE,-VERTICAL,-RANGE),center.offset(RANGE,VERTICAL,RANGE))){
   if(!within(center,p))continue;var s=NativeLoadedWorld.state(l,p);if(s==null||!s.is(LabRegistry.TESLA.get()))continue;
   int d=distance(center,p);if(d<dBest){best=p.immutable();dBest=d;tied=false;}else if(d==dBest)tied=true;
  }
  return tied?null:best;
 }
 static Scan scan(Level l,BlockPos controller,Direction ignored){
  Layout best=null;int dBest=Integer.MAX_VALUE;boolean tied=false;
  for(var p:BlockPos.betweenClosed(controller.offset(-RANGE,-VERTICAL,-RANGE),controller.offset(RANGE,VERTICAL,RANGE))){
   if(!within(controller,p)||!role(l,p,TeslaModuleBlock.Role.BASE))continue;
   BlockPos center=p.immutable();int n=0;
   while(n<TeslaDesign.MAX_SECONDARY&&role(l,center.above(n+1),TeslaModuleBlock.Role.SECONDARY))n++;
   if(n==0||!role(l,center.above(n+1),TeslaModuleBlock.Role.TOP))continue;
   for(int r=1;r<=TeslaDesign.MAX_RADIUS;r++){
    Layout next=new Layout(center,r,n);if(!valid(l,next))continue;
    int d=distance(center,controller);if(d<dBest){best=next;dBest=d;tied=false;}else if(d==dBest)tied=true;
   }
  }
  if(tied)return new Scan(null,"AMBIGUOUS TESLA STRUCTURE");
  if(best==null)return new Scan(null,"NO COMPLETE TESLA WITHIN 8 BLOCKS");
  if(!controller.equals(owner(l,best.center())))return new Scan(null,"TESLA ALREADY CLAIMED / CONTROLLER TIE");
  return new Scan(best,"FORMED");
 }
 static PersistentGridFootprint footprint(Level l,BlockPos master,Layout a){
  var s=NativeLoadedWorld.state(l,master);if(s==null)throw new IllegalArgumentException("Tesla master unavailable");
  var cells=new ArrayList<PersistentGridFootprint.Cell>();cells.add(PersistentGridFootprint.Cell.expected(master,s.getBlock(),s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING),-1,-1));
  cells.add(PersistentGridFootprint.Cell.expected(a.center(),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.BASE).get(),null,-1,-1));
  for(var pos:a.primary())cells.add(PersistentGridFootprint.Cell.expected(pos,LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.PRIMARY).get(),null,-1,-1));
  for(int j=1;j<=a.secondary();j++)cells.add(PersistentGridFootprint.Cell.expected(a.center().above(j),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.SECONDARY).get(),null,-1,-1));
  cells.add(PersistentGridFootprint.Cell.expected(a.top(),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.TOP).get(),null,-1,-1));return new PersistentGridFootprint(cells);
 }
 private static void bands(Level l,BlockPos p,TeslaModuleBlock.Role role,int bands){
  if(!role(l,p,role))return;var s=NativeLoadedWorld.state(l,p);if(s==null)return;
  if(s.getValue(TeslaModuleBlock.BANDS)!=bands)l.setBlock(p,s.setValue(TeslaModuleBlock.BANDS,bands),3);
 }
 static void syncVisuals(Level l,Layout a,TeslaDesign d){
  var primary=a.primary();for(int j=0;j<primary.size();j++)bands(l,primary.get(j),TeslaModuleBlock.Role.PRIMARY,TeslaWindingVisual.bands(d.primarySectionTurns(j)));
  for(int j=0;j<a.secondary();j++)bands(l,a.center().above(j+1),TeslaModuleBlock.Role.SECONDARY,TeslaWindingVisual.bands(d.secondarySectionTurns(j)));
 }
 static void clearVisuals(Level l,Layout a){
  if(a==null)return;
  for(var p:a.primary())bands(l,p,TeslaModuleBlock.Role.PRIMARY,4);
  for(int j=1;j<=a.secondary();j++)bands(l,a.center().above(j),TeslaModuleBlock.Role.SECONDARY,4);
 }
}
