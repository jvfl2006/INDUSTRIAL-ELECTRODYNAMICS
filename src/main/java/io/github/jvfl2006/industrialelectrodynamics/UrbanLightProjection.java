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
 static final int REFRESH=20, LEASE=45, MAX_POINTS=160, GEOMETRY_REFRESH=80;
 private record Lease(int level,long expires){}
 private record Cached(LabKind kind,Direction facing,int brightness,long created,Map<BlockPos,Integer> points){}
 private static final Map<ServerLevel,Map<BlockPos,Cached>> PLANS=new WeakHashMap<>();
 private static final Map<ServerLevel,Map<BlockPos,Map<BlockPos,Lease>>> CELLS=new WeakHashMap<>();
 private static final Map<ServerLevel,Map<BlockPos,Set<BlockPos>>> SOURCES=new WeakHashMap<>();
 private static final Map<ServerLevel,Long> LAST_SWEEP=new WeakHashMap<>();
 private UrbanLightProjection(){}
 static int range(LabKind k){return switch(k){
  case URBAN_STREET_LED -> 40;case URBAN_STREET_SODIUM -> 36;case URBAN_FLOODLIGHT -> 56;
  case URBAN_HIGH_BAY -> 32;case URBAN_CEILING_LED -> 10;case URBAN_TUBE_LIGHT -> 14;
  default -> 0;};}
 static int levelAt(int brightness,double distance,int range){
  if(brightness<=0||range<=0||distance>range)return 0;
  double fraction=distance/range;
  // Game-calibrated surface brightness: hold useful light at road height,
  // then taper near the edge. Native propagation still falls by one per block.
  return Math.max(0,Math.min(15,(int)Math.round(brightness*(1-.12*fraction*fraction))));
 }
 static List<Vec3> directions(LabKind kind,Direction facing){
  Vec3 forward=new Vec3(facing.getStepX(),0,facing.getStepZ());
  Vec3 right=new Vec3(-forward.z,0,forward.x);
  boolean flood=kind==LabKind.URBAN_FLOODLIGHT;
  boolean street=kind==LabKind.URBAN_STREET_LED||kind==LabKind.URBAN_STREET_SODIUM;
  Vec3 axis=flood?forward.add(0,-.62,0).normalize():street?forward.scale(.22).add(0,-1,0).normalize():new Vec3(0,-1,0);
  Vec3 vertical=right.cross(axis).normalize();
  double wide=flood?.58:street?1.05:kind==LabKind.URBAN_HIGH_BAY?.80:.65;
  double deep=flood?.48:street?.75:wide;
  var rays=new ArrayList<Vec3>();rays.add(axis);
  int divisions=street||flood?6:kind==LabKind.URBAN_HIGH_BAY?4:3;
  // A filled footprint instead of only eight rays around its perimeter.
  for(int i=-divisions;i<=divisions;i++)for(int j=-divisions;j<=divisions;j++){
   if(i==0&&j==0)continue;double u=(double)i/divisions,v=(double)j/divisions;
   if(u*u+v*v>1.15)continue;
   rays.add(axis.add(right.scale(wide*u)).add(vertical.scale(deep*v)).normalize());
  }
  if(street)rays.add(new Vec3(0,-1,0));
  return rays;
 }
 enum Cell {OPEN,OBSTACLE,UNAVAILABLE}
 static Map<BlockPos,Integer> plan(BlockPos source,LabKind kind,Direction facing,int brightness,java.util.function.Function<BlockPos,Cell> sample){
  Map<BlockPos,Integer> hits=new LinkedHashMap<>(),fill=new LinkedHashMap<>();
  if(brightness<=0)return hits;
  int reach=range(kind);if(reach<=0)return hits;
  Vec3 origin=source.getCenter().add(0,-.40,0);
  if(kind==LabKind.URBAN_FLOODLIGHT)origin=source.getCenter().add(facing.getStepX()*.40,-.05,facing.getStepZ()*.40);
  var rays=directions(kind,facing);Vec3 axis=rays.get(0);
  for(Vec3 ray:rays){
   BlockPos last=null;double lastDistance=0;boolean hit=false;var path=new ArrayList<BlockPos>();
   for(double d=.5;d<=reach;d+=.5){
    BlockPos pos=BlockPos.containing(origin.add(ray.scale(d)));
    if(pos.equals(source)||pos.equals(last))continue;
    Cell cell=sample.apply(pos);
    if(cell==Cell.UNAVAILABLE)break;
    if(cell==Cell.OBSTACLE){hit=true;break;}
    last=pos.immutable();lastDistance=d;path.add(last);
   }
   if(last==null||lastDistance<1)continue;
   if(hit){
    // Suspend emitters two cells back from the receiving surface. Keep every
    // emitter on its unobstructed ray; do not tunnel through ceilings/walls.
    BlockPos emitter=path.get(0);
    boolean downward=ray.y<-.5&&sample.apply(last.below())==Cell.OBSTACLE;
    int clearance=Math.min(2,Math.max(0,(int)(lastDistance/4)));
    for(int i=path.size()-1;i>=0;i--){var candidate=path.get(i);int separation=downward?candidate.getY()-last.getY():candidate.distManhattan(last);if(separation>=clearance){emitter=candidate;break;}}
    double edge=Math.max(0,Math.min(1,(.90-ray.dot(axis))/.25));
    int level=Math.max(1,(int)Math.round(levelAt(brightness,lastDistance,reach)*(1-.16*edge*edge)));
    add(hits,emitter,level);
   }else if(lastDistance>=5){
    // Do not create a constellation of high-intensity spots in empty air.
    add(fill,last,Math.max(1,levelAt(brightness,lastDistance,reach)-4));
   }
  }
  // Prioritize the cell touching a road/floor/wall over light suspended in the air.
  for(var e:fill.entrySet())if(!hits.containsKey(e.getKey()))add(hits,e.getKey(),e.getValue());
  return hits;
 }
 static void update(ServerLevel world,BlockPos source,LabKind kind,Direction facing,int brightness){
  source=source.immutable();long now=world.getGameTime();
  var cells=CELLS.computeIfAbsent(world,w->new HashMap<>());
  var sources=SOURCES.computeIfAbsent(world,w->new HashMap<>());
  var plans=PLANS.computeIfAbsent(world,w->new HashMap<>());
  if(now-LAST_SWEEP.getOrDefault(world,now-200)>=200){
   LAST_SWEEP.put(world,now);
   cells.entrySet().removeIf(e->{e.getValue().values().removeIf(l->l.expires<=now);return e.getValue().isEmpty();});
   sources.entrySet().removeIf(e->e.getValue().stream().noneMatch(p->cells.containsKey(p)&&cells.get(p).containsKey(e.getKey())));
   plans.keySet().retainAll(sources.keySet());
  }
  var cached=plans.get(source);
  Map<BlockPos,Integer> next;
  if(brightness<=0){next=Map.of();plans.remove(source);}
  else if(cached!=null&&cached.kind==kind&&cached.facing==facing&&cached.brightness==brightness&&now-cached.created<GEOMETRY_REFRESH)next=cached.points;
  else {next=plan(source,kind,facing,brightness,pos->{
   if(world.isOutsideBuildHeight(pos)||!world.hasChunkAt(pos))return Cell.UNAVAILABLE;
   var state=world.getBlockState(pos);
   return state.isAir()||state.is(LabRegistry.URBAN_PROJECTED_LIGHT.get())?Cell.OPEN:Cell.OBSTACLE;
  });plans.put(source,new Cached(kind,facing,brightness,now,Map.copyOf(next)));}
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
 static void unload(ServerLevel w){CELLS.remove(w);SOURCES.remove(w);LAST_SWEEP.remove(w);PLANS.remove(w);}
}
