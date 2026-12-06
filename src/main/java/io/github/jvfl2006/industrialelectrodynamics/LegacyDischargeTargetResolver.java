package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.LivingEntity;
import java.util.*;
import java.util.function.Predicate;
import io.github.jvfl2006.industrialelectrodynamics.physics.DischargeRanking;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.*;
import static io.github.jvfl2006.industrialelectrodynamics.DischargeTargetResolver.*;
/** PG-only target discovery retained for the comparative/migration baseline. */
final class LegacyDischargeTargetResolver {
 static boolean exposed(GridEntity g){return g.gridKind().exposed()||g.gridKind()==GridKind.GROUND||g.gridKind()==GridKind.MESH;}
 static boolean valid(ServerLevel l,Vec3 origin,Target t){
  if(t==null)return false;
  if(t.kind()==Kind.CABLE||t.kind()==Kind.ENTITY)return refresh(l,origin,t)!=null;
  if(!l.hasChunkAt(t.block())||origin.distanceToSqr(t.point())>36)return false;
  if(t.kind()==Kind.EARTH)return EarthNetwork.at(l,t.block())>0&&clear(l,origin,t.point(),t.block());
  if(t.kind()==Kind.TERMINAL){
   var ep=new BlockWireEndpoint(t.block(),t.terminal());
   if(t.terminal()<0||!ep.isValid(l))return false;
   for(Vec3 now:DischargeConductors.points(l,ep))if(now.distanceToSqr(t.point())<.001&&clear(l,origin,now,BlockPos.containing(now)))return true;return false;
  }
  var s=l.getBlockState(t.block());Vec3 now=surface(l,t.block(),origin);
  return !(s.getBlock() instanceof TeslaModuleBlock)&&!(s.getBlock() instanceof TeslaBlock)&&ElectricalMaterialRegistry.conductor(s)&&now!=null&&now.distanceToSqr(t.point())<.001&&clear(l,origin,t.point(),t.block());
 }
 static Target refresh(ServerLevel l,Vec3 a,Target t){
  if(t==null)return null;
  if(t.kind()==Kind.EARTH){if(!l.hasChunkAt(t.block())||EarthNetwork.at(l,t.block())<=0)return null;var p=surface(l,t.block(),a);return p!=null&&a.distanceToSqr(p)<=36&&clear(l,a,p,t.block())?new Target(t.block(),-1,p,t.kind(),t.returnPath()):null;}
  if(t.kind()==Kind.METAL){if(!l.hasChunkAt(t.block()))return null;Vec3 v=surface(l,t.block(),a);if(v==null)return null;var updated=new Target(t.block(),-1,v,t.kind(),t.returnPath());return valid(l,a,updated)?updated:null;}
  if(t.kind()==Kind.TERMINAL){var ep=new BlockWireEndpoint(t.block(),t.terminal());Vec3 best=null;double d=Double.POSITIVE_INFINITY;for(var p:DischargeConductors.points(l,ep)){double q=a.distanceToSqr(p);if(q<d&&clear(l,a,p,BlockPos.containing(p))){best=p;d=q;}}return best!=null&&d<=36?new Target(t.block(),t.terminal(),best,t.kind(),t.returnPath()):null;}
  if(t.kind()!=Kind.CABLE&&t.kind()!=Kind.ENTITY)return valid(l,a,t)?t:null;
  var e=l.getEntity(t.entityId());Vec3 v;
  if(t.kind()==Kind.CABLE&&e instanceof WireEntity c)v=DischargeConductors.nearest(c,a);
  else if(t.kind()==Kind.ENTITY&&e instanceof LivingEntity living&&EntityArcTarget.eligible(living))v=EntityArcTarget.point(living,a);
  else return null;
  if(v==null||v.distanceToSqr(a)>36||!clear(l,a,v,null))return null;
  return new Target(BlockPos.containing(v),-1,v,t.kind(),ConductiveStructure.Return.UNKNOWN,t.entityId());
 }
 private static Target classify(ServerLevel l,Target t,ConductiveStructure.Search search){
  return t.kind()==Kind.METAL?new Target(t.block(),-1,t.point(),t.kind(),search.classify(t.block())):t;
 }
 static Target find(ServerLevel l,BlockPos top,Vec3 a,double reach){return find(l,top,a,reach,t->true);}
 static Target find(ServerLevel l,BlockPos top,Vec3 a,double reach,Predicate<Target> allowed){
  if(!Double.isFinite(reach)||reach<=0)return null;reach=Math.min(6,reach);int range=(int)Math.ceil(reach)+1;
  // Bounded nearest geometry shortlist. Expensive material/earth checks only
  // run on this shortlist. Never load chunks or inspect the entire world.
  double limit=reach*reach;Comparator<Target> order=Comparator.comparingDouble(t->a.distanceToSqr(t.point()));
  var queue=new PriorityQueue<Target>(24,order.reversed());
  for(var p:BlockPos.betweenClosed(top.offset(-range,-range,-range),top.offset(range,range,range))){
   if(!l.hasChunkAt(p)||Vec3.atCenterOf(p).distanceToSqr(a)>(reach+.87)*(reach+.87))continue;
    var state=l.getBlockState(p);if(state.isAir()||state.getBlock() instanceof TeslaModuleBlock||state.getBlock() instanceof TeslaBlock)continue;
   var master=LargeEquipmentAssembly.master(l,p);var electric=IElectric.getAt(l,p);
   if(electric!=null&&electric.terminalCount()>0){
    for(int j=0;j<Math.min(32,electric.terminalCount());j++){
     var ep=new BlockWireEndpoint(master.immutable(),j);
     if(!ep.isValid(l))continue;
     for(Vec3 v:DischargeConductors.points(l,ep))if(BlockPos.containing(v).equals(p))
      offer(queue,order,allowed,a,limit,new Target(master.immutable(),j,v,Kind.TERMINAL,l.getBlockEntity(master) instanceof GridEntity g&&g.groundedElectrode()?ConductiveStructure.Return.EARTH_LINK:ConductiveStructure.Return.UNKNOWN));
    }
   }else if(ElectricalMaterialRegistry.conductor(state)){
    Vec3 v=surface(l,p,a);if(v!=null)offer(queue,order,allowed,a,limit,new Target(p.immutable(),-1,v,Kind.METAL,ConductiveStructure.Return.UNKNOWN));
   }
  }
  var area=new AABB(a,a).inflate(reach);int checked=0;
  for(var c:l.getEntitiesOfClass(WireEntity.class,area)){if(++checked>32)break;Vec3 v=DischargeConductors.nearest(c,a);if(v!=null)offer(queue,order,allowed,a,limit,new Target(BlockPos.containing(v),-1,v,Kind.CABLE,ConductiveStructure.Return.UNKNOWN,c.getId()));}
  checked=0;for(var e:l.getEntitiesOfClass(LivingEntity.class,area,EntityArcTarget::eligible)){if(++checked>32)break;Vec3 v=EntityArcTarget.point(e,a);offer(queue,order,allowed,a,limit,new Target(BlockPos.containing(v),-1,v,Kind.ENTITY,ConductiveStructure.Return.UNKNOWN,e.getId()));}
  var structure=new ConductiveStructure.Search(l);double score=Double.POSITIVE_INFINITY;Target result=null;
  var candidates=new ArrayList<>(queue);candidates.sort(order.thenComparingLong(t->t.block().asLong()).thenComparingInt(Target::terminal).thenComparingInt(Target::entityId));
  for(var t:candidates){
   if(!clear(l,a,t.point(),t.kind()==Kind.TERMINAL?BlockPos.containing(t.point()):t.kind()==Kind.METAL?t.block():null))continue;
   t=classify(l,t,structure);if(!allowed.test(t))continue;
   double cost=DischargeRanking.score(a.distanceTo(t.point()),coupling(l,t),returnQuality(t));
   if(cost<score){score=cost;result=t;}
  }
  return result;
 }
 private static void offer(PriorityQueue<Target> q,Comparator<Target> order,Predicate<Target> allowed,Vec3 a,double limit,Target t){
  double d=a.distanceToSqr(t.point());if(!Double.isFinite(d)||d<.015*.015||d>=limit||!allowed.test(t))return;
  if(q.size()<24)q.add(t);else if(order.compare(t,q.peek())<0){q.poll();q.add(t);}
 }

}
