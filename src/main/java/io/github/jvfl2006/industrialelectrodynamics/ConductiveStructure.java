package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
/** Bounded connected-component snapshot of tagged solid metal. This is a game
 * connectivity classification, NOT a conductive MNA branch or real soil model.
 * No chunk loads, no traversal through insulating or unknown blocks.
 * A grounded component may contact qualified natural terrain or an active IED electrode.
 * Cache belongs to one search and is discarded before the next search. */
final class ConductiveStructure {
 enum Return { FLOATING, EARTH_LINK, UNKNOWN }
 static final int MAX_CELLS=128;
 record Component(Set<BlockPos> cells,boolean complete){}
 static boolean isMetal(ServerLevel l,BlockPos p){var s=l.getBlockState(p);var key=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock());if(IndustrialElectrodynamics.MOD_ID.equals(key.getNamespace())){if(key.getPath().equals("tesla_controller"))return false;for(var k:GridKind.values())if(k.id.equals(key.getPath()))return false;}return !(s.getBlock() instanceof TeslaModuleBlock)&&ElectricalMaterialRegistry.conductor(s);}
 /** Neighbouring collision boxes must actually meet at their shared face. */
 static boolean faceContact(ServerLevel l,BlockPos p,BlockPos q){
  if(!l.hasChunkAt(p)||!l.hasChunkAt(q))return false;
  var a=l.getBlockState(p).getCollisionShape(l,p).toAabbs();var b=l.getBlockState(q).getCollisionShape(l,q).toAabbs();
  for(var x:a)for(var y:b)if(x.move(p).inflate(.001).intersects(y.move(q)))return true;return false;
 }
 static Component component(ServerLevel l,BlockPos start){
  var seen=new HashSet<BlockPos>();var queue=new ArrayDeque<BlockPos>();boolean complete=true;
  if(!l.hasChunkAt(start)||!isMetal(l,start))return new Component(Set.of(),false);
  seen.add(start.immutable());queue.add(start.immutable());
  while(!queue.isEmpty()){var p=queue.remove();for(Direction d:Direction.values()){
   var q=p.relative(d);if(!l.hasChunkAt(q)){complete=false;continue;}
   if(seen.contains(q)||!isMetal(l,q)||!faceContact(l,p,q))continue;if(seen.size()>=MAX_CELLS){complete=false;continue;}
   seen.add(q.immutable());queue.add(q.immutable());
  }}return new Component(Set.copyOf(seen),complete);
 }
 static final class Search {
  private final ServerLevel level;private final Map<BlockPos,Return> cached=new HashMap<>();private int budget=1024;
  Search(ServerLevel l){level=l;}
  Return classify(BlockPos start){
   var old=cached.get(start);if(old!=null)return old;
   if(!level.hasChunkAt(start)||!ElectricalMaterialRegistry.conductor(level.getBlockState(start)))return Return.UNKNOWN;
   Set<BlockPos> seen=new HashSet<>();ArrayDeque<BlockPos> open=new ArrayDeque<>();
   seen.add(start.immutable());open.add(start.immutable());boolean earth=false,truncated=false;
   while(!open.isEmpty()){
    if(budget--<=0){truncated=true;break;}var p=open.remove();
    if(EarthNetwork.metal(level,p)>0||EarthNetwork.electrodeQuality(level,p)>0){earth=true;break;}
    for(Direction d:Direction.values()){
     var q=p.relative(d);if(!level.hasChunkAt(q)){truncated=true;continue;}
     if(EarthNetwork.electrodeContact(level,p,q)>0){earth=true;break;}
     if(!isMetal(level,q)||seen.contains(q)||!faceContact(level,p,q))continue;
     if(seen.size()>=MAX_CELLS){truncated=true;continue;}
     seen.add(q.immutable());open.add(q.immutable());
    }
    if(earth)break;
   }
   Return result=earth?Return.EARTH_LINK:truncated?Return.UNKNOWN:Return.FLOATING;
   for(var p:seen)cached.put(p,result);return result;
  }
 }
}
