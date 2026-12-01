package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
/** Bounded connected-component snapshot of tagged solid metal. This is a game
 * connectivity classification, NOT a conductive MNA branch or real soil model.
 * No chunk loads, no traversal through insulating or unknown blocks.
 * A grounded component requires an existing active IED grounding electrode.
 * Cache belongs to one search and is discarded before the next search. */
final class ConductiveStructure {
 enum Return { FLOATING, EARTH_LINK, UNKNOWN }
 static final int MAX_CELLS=128;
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
    if(level.getBlockEntity(p) instanceof GridEntity g&&g.groundedElectrode()){earth=true;break;}
    for(Direction d:Direction.values()){
     var q=p.relative(d);if(!level.hasChunkAt(q)){truncated=true;continue;}
     if(level.getBlockEntity(q) instanceof GridEntity g&&g.groundedElectrode()){earth=true;break;}
     if(!ElectricalMaterialRegistry.conductor(level.getBlockState(q))||seen.contains(q))continue;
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
