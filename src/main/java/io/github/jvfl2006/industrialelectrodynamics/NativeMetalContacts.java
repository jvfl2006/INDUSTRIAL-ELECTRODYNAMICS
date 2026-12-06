package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;

/** Complete loaded metal components create the same finite passive star as
 * the legacy bridge, in the native graph only. No per-block circuit nodes,
 * permanent cables, force loads or links through truncated components. */
final class NativeMetalContacts {
    private NativeMetalContacts(){}
    static List<NativeEarthTopology.Contact> scan(ServerLevel l,EmbeddedPermanentGrid grid,List<NativeWorldConductors.Port> ports){
        var near=new HashMap<BlockPos,List<NativeWorldConductors.Port>>();
        for(var p:ports){
            var d=grid.deviceSpec(p.terminal().device()).orElse(null);if(d==null||!d.type().startsWith("grid:"))continue;
            var kind=GridKind.valueOf(d.type().substring(5));if(!kind.exposed()&&kind!=GridKind.GROUND&&kind!=GridKind.MESH)continue;
            var cell=BlockPos.containing(p.point());
            for(Direction dir:Direction.values()){
                var q=cell.relative(dir);if(!NativeLoadedWorld.loaded(l,q)||!ConductiveStructure.isMetal(l,q)||!DischargeTargetResolver.touchesMetal(l,q,p.point()))continue;
                near.computeIfAbsent(q.immutable(),k->new ArrayList<>()).add(p);
            }
        }
        var seen=new HashSet<BlockPos>();var links=new ArrayList<NativeEarthTopology.Contact>();
        int groups=0;
        for(var cell:near.keySet().stream().sorted(Comparator.comparingLong(BlockPos::asLong)).toList()){
            if(seen.contains(cell))continue;if(++groups>64)break;
            var component=ConductiveStructure.component(l,cell);seen.addAll(component.cells());
            if(!component.complete())continue;
            var terminals=new TreeSet<EmbeddedPermanentGrid.Terminal>(Comparator.comparing(EmbeddedPermanentGrid.Terminal::device).thenComparingInt(EmbeddedPermanentGrid.Terminal::index));
            for(var p:component.cells())for(var port:near.getOrDefault(p,List.of()))terminals.add(port.terminal());
            if(terminals.size()<2||terminals.size()>16)continue;
            var first=terminals.first();
            for(var t:terminals.tailSet(first,false))links.add(new NativeEarthTopology.Contact(first,t));
        }
        return List.copyOf(links);
    }
}
