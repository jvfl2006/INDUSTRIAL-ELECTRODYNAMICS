package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.resources.ResourceLocation;

/** A device destruction plan is derived from the authoritative graph, never
 * from stale entity NBT. The caller must publish physical removals/drops only
 * after the graph transaction succeeds. */
record NativeDeviceRemoval(UUID device,List<NativeCableViewState> cables){
    NativeDeviceRemoval{
        Objects.requireNonNull(device);cables=List.copyOf(cables);
        var ids=new HashSet<UUID>();for(var c:cables)if(!ids.add(c.id()))throw new IllegalArgumentException("duplicate incident cable");
    }
    static NativeDeviceRemoval prepare(EmbeddedPermanentGrid grid,UUID device){
        var cables=new ArrayList<NativeCableViewState>();
        for(var edge:grid.incidentCables(device)){
            if(UrbanDistributionBoard.virtualLink(grid,edge))continue;
            cables.add(grid.cableView(edge.id()).orElseThrow(()->new IllegalStateException("missing physical installation for "+edge.id())));
        }
        return new NativeDeviceRemoval(device,cables);
    }
    List<UUID> ids(){return cables.stream().map(NativeCableViewState::id).toList();}
    int recoverable(NativeCableViewState cable){return cable.physical().thermal().conductorFailed()?0:cable.installation().count();}
    void apply(EmbeddedGridSavedData data){
        if(!equals(prepare(data.grid(),device)))throw new IllegalArgumentException("stale device removal plan");
        data.editTopology(List.of(device),ids(),List.of(),List.of());
    }
}
