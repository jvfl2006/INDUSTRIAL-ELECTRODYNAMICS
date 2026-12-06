package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.function.Predicate;
import io.github.jvfl2006.industrialelectrodynamics.physics.DischargeRanking;
import net.minecraft.world.entity.LivingEntity;
/** Shared world material/geometry lookup for game visual discharges.
 * Not a real flashover prediction. Grid-to-grid conducting arcs continue to
 * use their existing MNA branch and are not replaced by visual events. */
final class DischargeTargetResolver {
 enum Kind { TERMINAL, METAL, CABLE, ENTITY, EARTH }
 record Target(BlockPos block,int terminal,Vec3 point,Kind kind,ConductiveStructure.Return returnPath,int entityId){
  Target(BlockPos b,int t,Vec3 p,Kind k,ConductiveStructure.Return r){this(b,t,p,k,r,-1);}
 }
 static boolean clear(ServerLevel l,Vec3 a,Vec3 b,BlockPos allowed){
  if(!l.hasChunkAt(BlockPos.containing(a))||!l.hasChunkAt(BlockPos.containing(b)))return false;
  int steps=Math.max(1,(int)Math.ceil(a.distanceTo(b)*2));for(int i=1;i<steps;i++)if(!l.hasChunkAt(BlockPos.containing(a.lerp(b,i/(double)steps))))return false;
  // Terminals are represented by centre points, frequently inside their own
  // collision box. Exit that connected local solid before tracing the air gap.
  var origin=BlockPos.containing(a);Vec3 d=b.subtract(a);double length=d.length();
  if(length<1e-6)return false;
  double exit=0;
  var shape=l.getBlockState(origin).getCollisionShape(l,origin);
  for(int pass=0;pass<8;pass++){
   boolean changed=false;Vec3 at=a.add(d.scale(Math.min(1,exit+1e-6)));
   for(AABB local:shape.toAabbs()){
    var box=local.move(origin).inflate(1e-6);if(!box.contains(at))continue;
    double x=d.x>1e-9?(box.maxX-a.x)/d.x:d.x< -1e-9?(box.minX-a.x)/d.x:Double.POSITIVE_INFINITY;
    double y=d.y>1e-9?(box.maxY-a.y)/d.y:d.y< -1e-9?(box.minY-a.y)/d.y:Double.POSITIVE_INFINITY;
    double z=d.z>1e-9?(box.maxZ-a.z)/d.z:d.z< -1e-9?(box.minZ-a.z)/d.z:Double.POSITIVE_INFINITY;
    double t=Math.min(x,Math.min(y,z));if(t>exit){exit=t;changed=true;}
   }
   if(!changed)break;
  }
  if(exit>=1)return false;
  var from=a.add(d.scale(Math.min(.999999,exit+1e-5/length)));
  var hit=l.clip(new ClipContext(from,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,null));
  return hit.getType()==HitResult.Type.MISS||allowed!=null&&hit.getBlockPos().equals(allowed);
 }
 /** Nearest collision-shape surface, so narrow rods do not aim at empty space. */
 static Vec3 surface(ServerLevel l,BlockPos p,Vec3 a){
  var shape=l.getBlockState(p).getCollisionShape(l,p);Vec3 best=null;double d=Double.POSITIVE_INFINITY;
  for(AABB box:shape.toAabbs()){
   var w=box.move(p);double x=Math.max(w.minX,Math.min(w.maxX,a.x)),y=Math.max(w.minY,Math.min(w.maxY,a.y)),z=Math.max(w.minZ,Math.min(w.maxZ,a.z));
   Vec3 point=new Vec3(x,y,z);double v=point.distanceToSqr(a);if(v<d){best=point;d=v;}
  }
  return best;
 }
 static boolean touchesMetal(ServerLevel l,BlockPos metal,Vec3 terminal){
  if(terminal==null)return false;
  Vec3 surface=surface(l,metal,terminal);
  return surface!=null&&surface.distanceToSqr(terminal)<=.27*.27;
 }
 static double coupling(ServerLevel l,Target t){
  if(t.kind()==Kind.METAL)return ElectricalMaterialRegistry.profile(l.getBlockState(t.block())).coupling;
  return 1;
 }
 static double returnQuality(Target t){return t.returnPath()==ConductiveStructure.Return.EARTH_LINK?1:t.returnPath()==ConductiveStructure.Return.FLOATING?.65:.85;}
}
