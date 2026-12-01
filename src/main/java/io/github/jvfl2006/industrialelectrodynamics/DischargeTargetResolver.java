package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import org.patryk3211.powergrid.electricity.base.IElectric;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
/** Shared world material/geometry lookup for game visual discharges.
 * Not a real flashover prediction. Grid-to-grid conducting arcs continue to
 * use their existing MNA branch and are not replaced by visual events. */
final class DischargeTargetResolver {
 enum Kind { TERMINAL, METAL, CABLE, ENTITY }
 record Target(BlockPos block,int terminal,Vec3 point,Kind kind,ConductiveStructure.Return returnPath,int entityId){
  Target(BlockPos b,int t,Vec3 p,Kind k,ConductiveStructure.Return r){this(b,t,p,k,r,-1);}
 }
 static boolean exposed(GridEntity g){return g.gridKind().exposed()||g.gridKind()==GridKind.GROUND||g.gridKind()==GridKind.MESH;}
 static boolean clear(ServerLevel l,Vec3 a,Vec3 b,BlockPos allowed){
  if(!l.hasChunkAt(BlockPos.containing(b)))return false;
  var hit=l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,null));
  return hit.getType()==HitResult.Type.MISS||allowed!=null&&hit.getBlockPos().equals(allowed);
 }
 static boolean valid(ServerLevel l,Vec3 origin,Target t){
  if(t==null)return false;
  if(t.kind()==Kind.CABLE||t.kind()==Kind.ENTITY)return refresh(l,origin,t)!=null;
  if(!l.hasChunkAt(t.block())||origin.distanceToSqr(t.point())>36)return false;
  if(t.kind()==Kind.TERMINAL){
   if(!(l.getBlockEntity(t.block()) instanceof GridEntity g)||!exposed(g)||t.terminal()<0||t.terminal()>=g.gridKind().terminals)return false;
   Vec3 now=IElectric.getTerminalPos(l,t.block(),t.terminal());
   return now.distanceToSqr(t.point())<.001&&clear(l,origin,now,t.block());
  }
  var s=l.getBlockState(t.block());
  return !(s.getBlock() instanceof TeslaModuleBlock)&&!(s.getBlock() instanceof TeslaBlock)&&ElectricalMaterialRegistry.conductor(s)&&clear(l,origin,t.point(),t.block());
 }
 static Target refresh(ServerLevel l,Vec3 a,Target t){
  if(t==null)return null;
  if(t.kind()!=Kind.CABLE&&t.kind()!=Kind.ENTITY)return valid(l,a,t)?t:null;
  var e=l.getEntity(t.entityId());Vec3 v;
  if(t.kind()==Kind.CABLE&&e instanceof HangingWireEntity c)v=NativeCableTarget.nearest(c,a);
  else if(t.kind()==Kind.ENTITY&&e instanceof LivingEntity living&&EntityArcTarget.eligible(living))v=EntityArcTarget.point(living,a);
  else return null;
  if(v==null||v.distanceToSqr(a)>36||!clear(l,a,v,null))return null;
  return new Target(BlockPos.containing(v),-1,v,t.kind(),ConductiveStructure.Return.UNKNOWN,t.entityId());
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
 static Target find(ServerLevel l,BlockPos top,Vec3 a,double reach){
  if(!Double.isFinite(reach)||reach<=0)return null;reach=Math.min(6,reach);int range=(int)Math.ceil(reach);double best=reach*reach;Target result=null;
  var structure=new ConductiveStructure.Search(l);
  for(var p:BlockPos.betweenClosed(top.offset(-range,-range,-range),top.offset(range,range,range))){
   if(p.equals(top)||!l.hasChunkAt(p))continue;
   var state=l.getBlockState(p);if(state.getBlock() instanceof TeslaModuleBlock||state.getBlock() instanceof TeslaBlock)continue;
   if(l.getBlockEntity(p) instanceof GridEntity g){
    if(!exposed(g))continue;
    for(int j=0;j<g.gridKind().terminals;j++){Vec3 v=IElectric.getTerminalPos(l,p,j);double d=a.distanceToSqr(v);
     if(d>=best||!clear(l,a,v,p))continue;best=d;result=new Target(p.immutable(),j,v,Kind.TERMINAL,g.groundedElectrode()?ConductiveStructure.Return.EARTH_LINK:ConductiveStructure.Return.UNKNOWN);}
   }else if(ElectricalMaterialRegistry.conductor(state)){
    Vec3 v=surface(l,p,a);if(v==null)continue;double d=a.distanceToSqr(v);
    if(d>=best||!clear(l,a,v,p))continue;best=d;result=new Target(p.immutable(),-1,v,Kind.METAL,ConductiveStructure.Return.UNKNOWN);
   }
  }
  var area=new AABB(a,a).inflate(reach);int checked=0;
  for(var c:l.getEntitiesOfClass(HangingWireEntity.class,area)){if(++checked>32)break;Vec3 v=NativeCableTarget.nearest(c,a);if(v==null)continue;double d=a.distanceToSqr(v);if(d>=best||!clear(l,a,v,null))continue;best=d;result=new Target(BlockPos.containing(v),-1,v,Kind.CABLE,ConductiveStructure.Return.UNKNOWN,c.getId());}
  checked=0;for(var e:l.getEntitiesOfClass(LivingEntity.class,area,EntityArcTarget::eligible)){if(++checked>32)break;Vec3 v=EntityArcTarget.point(e,a);double d=a.distanceToSqr(v);if(d>=best||!clear(l,a,v,null))continue;best=d;result=new Target(BlockPos.containing(v),-1,v,Kind.ENTITY,ConductiveStructure.Return.UNKNOWN,e.getId());}
  if(result!=null&&result.kind()==Kind.METAL)result=new Target(result.block(),-1,result.point(),Kind.METAL,structure.classify(result.block()));
  return result;
 }
}
