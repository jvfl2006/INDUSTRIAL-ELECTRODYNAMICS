package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
/** Bounded, server-owned white-light projection using ordinary light engine propagation.
 * Never replaces solid blocks, never forces chunks. Leases expire if a lamp stops refreshing.
 * The vanilla engine still diffuses around each sample; this is not a shadow-map renderer. */
final class UrbanLightProjection {
 static final int REFRESH=20, LEASE=45, MAX_POINTS=40;
 private record Lease(int level,long expires){}
 private static final Map<ServerLevel,Map<BlockPos,Map<BlockPos,Lease>>> CELLS=new WeakHashMap<>();
 private static final Map<ServerLevel,Map<BlockPos,Set<BlockPos>>> SOURCES=new WeakHashMap<>();
 private static final Map<ServerLevel,Long> LAST_SWEEP=new WeakHashMap<>();
 private UrbanLightProjection(){}
 static int range(LabKind k){return switch(k){
  case URBAN_STREET_LED -> 24;case URBAN_STREET_SODIUM -> 22;case URBAN_FLOODLIGHT -> 36;
  case URBAN_HIGH_BAY -> 22;case URBAN_CEILING_LED -> 8;case URBAN_TUBE_LIGHT -> 10;
  default -> 0;};}
 static int levelAt(int brightness,double distance,int range){
  if(brightness<=0||range<=0||distance>range)return 0;
  return Math.max(0,Math.min(15,(int)Math.round(brightness*(1-.65*distance/range))));
 }
 static List<Vec3> directions(LabKind kind,Direction facing){
  Vec3 forward=new Vec3(facing.getStepX(),0,facing.getStepZ());
  Vec3 right=new Vec3(-forward.z,0,forward.x);
  boolean flood=kind==LabKind.URBAN_FLOODLIGHT;
  boolean street=kind==LabKind.URBAN_STREET_LED||kind==LabKind.URBAN_STREET_SODIUM;
  Vec3 axis=flood?forward.add(0,-.40,0).normalize():street?forward.scale(.38).add(0,-1,0).normalize():new Vec3(0,-1,0);
  Vec3 vertical=right.cross(axis).normalize();
  double spread=flood?.43:street?.72:kind==LabKind.URBAN_HIGH_BAY?.52:.60;
  var rays=new ArrayList<Vec3>();rays.add(axis);
  for(int i=0;i<8;i++){double angle=i*Math.PI/4;rays.add(axis.add(right.scale(spread*Math.cos(angle))).add(vertical.scale(spread*Math.sin(angle))).normalize());}
  return rays;
 }
 static void update(ServerLevel world,BlockPos source,LabKind kind,Direction facing,int brightness){
  source=source.immutable();long now=world.getGameTime();
  var cells=CELLS.computeIfAbsent(world,w->new HashMap<>());
  var sources=SOURCES.computeIfAbsent(world,w->new HashMap<>());
  if(now-LAST_SWEEP.getOrDefault(world,now-200)>=200){
   LAST_SWEEP.put(world,now);
   cells.entrySet().removeIf(e->{e.getValue().values().removeIf(l->l.expires<=now);return e.getValue().isEmpty();});
   sources.entrySet().removeIf(e->e.getValue().stream().noneMatch(p->cells.containsKey(p)&&cells.get(p).containsKey(e.getKey())));
  }
  Map<BlockPos,Integer> next=new LinkedHashMap<>();
  if(brightness>0){
   int reach=range(kind);
   for(Vec3 ray:directions(kind,facing)){
    BlockPos last=null;double lastDistance=0,nextSample=6;
    for(double d=1;d<=reach;d+=.5){
     BlockPos p=BlockPos.containing(source.getCenter().add(ray.scale(d)));
     if(p.equals(source))continue;
     if(world.isOutsideBuildHeight(p)||!world.hasChunkAt(p))break;
     var s=world.getBlockState(p);
     if(!s.isAir()&&!s.is(LabRegistry.URBAN_PROJECTED_LIGHT.get()))break;
     last=p.immutable();lastDistance=d;
     if(d>=nextSample){add(next,last,levelAt(brightness,d,reach));nextSample+=8;}
    }
    if(last!=null&&lastDistance>=3)add(next,last,levelAt(brightness,lastDistance,reach));
   }
  }
  Set<BlockPos> old=sources.getOrDefault(source,Set.of());var touched=new HashSet<>(old);touched.addAll(next.keySet());
  for(BlockPos p:old)if(!next.containsKey(p)){var leases=cells.get(p);if(leases!=null)leases.remove(source);}
  for(var entry:next.entrySet())cells.computeIfAbsent(entry.getKey(),p->new HashMap<>()).put(source,new Lease(entry.getValue(),now+LEASE));
  if(next.isEmpty())sources.remove(source);else sources.put(source,Set.copyOf(next.keySet()));
  for(BlockPos p:touched)if(world.hasChunkAt(p))reconcile(world,p);
 }
 private static void add(Map<BlockPos,Integer> points,BlockPos p,int value){if(value>0&&(points.containsKey(p)||points.size()<MAX_POINTS))points.merge(p,value,Math::max);}
 static void reconcile(ServerLevel world,BlockPos p){
  if(!world.hasChunkAt(p))return;
  var block=LabRegistry.URBAN_PROJECTED_LIGHT.get();var state=world.getBlockState(p);
  var cells=CELLS.get(world);var leases=cells==null?null:cells.get(p);int value=0;long now=world.getGameTime();
  if(leases!=null){leases.values().removeIf(l->l.expires<=now);for(Lease l:leases.values())value=Math.max(value,l.level);if(leases.isEmpty())cells.remove(p);}
  if(value==0){if(state.is(block))world.setBlock(p,Blocks.AIR.defaultBlockState(),2);return;}
  if(!state.isAir()&&!state.is(block))return;
  if(!state.is(block)||state.getValue(UrbanProjectedLightBlock.LEVEL)!=value)world.setBlock(p,block.defaultBlockState().setValue(UrbanProjectedLightBlock.LEVEL,value),2);
  world.scheduleTick(p,block,10);
 }
 static void unload(ServerLevel w){CELLS.remove(w);SOURCES.remove(w);LAST_SWEEP.remove(w);}
}
