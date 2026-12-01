package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.TeslaDesign;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
/** Bounded deterministic ring scan. Exactly one controller per primary ring.
 * A ring of 8r primary modules surrounds a base; the vertical air-core
 * secondary ends in one top-load module. All parts are manually placed. */
final class TeslaStructure {
 record Layout(BlockPos center,int radius,int secondary){
  BlockPos top(){return center.above(secondary+1);}
 }
 record Scan(Layout layout,String reason){}
 private static boolean role(Level l,BlockPos p,TeslaModuleBlock.Role role){return l.hasChunkAt(p)&&l.getBlockState(p).getBlock() instanceof TeslaModuleBlock b&&b.role==role;}
 static Scan scan(Level l,BlockPos controller,Direction front){
  Layout found=null;
  for(int r=1;r<=TeslaDesign.MAX_RADIUS;r++){
   BlockPos center=controller.relative(front.getOpposite(),r+1);
   if(!role(l,center,TeslaModuleBlock.Role.BASE))continue;
   boolean ok=true;
   for(int x=-r;x<=r&&ok;x++)for(int z=-r;z<=r&&ok;z++)if(Math.max(Math.abs(x),Math.abs(z))==r){
    BlockPos p=center.offset(x,0,z);if(!role(l,p,TeslaModuleBlock.Role.PRIMARY)){ok=false;break;}
    for(Direction d:Direction.Plane.HORIZONTAL){BlockPos q=p.relative(d);if(!l.hasChunkAt(q)){ok=false;break;}if(!q.equals(controller)&&l.getBlockState(q).getBlock() instanceof TeslaBlock){ok=false;break;}}
   }
   if(!ok)continue;
   int n=0;while(n<TeslaDesign.MAX_SECONDARY&&role(l,center.above(n+1),TeslaModuleBlock.Role.SECONDARY))n++;
   if(n==0||!role(l,center.above(n+1),TeslaModuleBlock.Role.TOP))continue;
   if(found!=null)return new Scan(null,"AMBIGUOUS PRIMARY RING");
   found=new Layout(center.immutable(),r,n);
  }
  return found==null?new Scan(null,"BUILD PRIMARY RING, BASE, SECONDARY AND TOP"):new Scan(found,"FORMED");
 }
}
