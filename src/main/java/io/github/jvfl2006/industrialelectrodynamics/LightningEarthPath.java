package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal;

/** Conservative metallic continuity test for a dedicated interception path.
 * A scheduling island is not evidence of continuity: open switches, transformers,
 * arresters and active sources are never counted as shield-wire conductors. */
final class LightningEarthPath {
    record Edge(EmbeddedPermanentGrid.Terminal a,EmbeddedPermanentGrid.Terminal b,double ohms){
        Edge {if(a.equals(b)||!Double.isFinite(ohms)||ohms<0)throw new IllegalArgumentException("Invalid metallic edge");}
    }
    private record Visit(EmbeddedPermanentGrid.Terminal port,double ohms){}
    private final Map<EmbeddedPermanentGrid.Terminal,List<Edge>> adjacency=new HashMap<>();
    private final Map<EmbeddedPermanentGrid.Terminal,Double> ground;
    private final List<Edge> edges;
    private final Map<EmbeddedPermanentGrid.Terminal,Double> distances=new HashMap<>();
    LightningEarthPath(Collection<Edge> edges,Map<EmbeddedPermanentGrid.Terminal,Double> ground){
        this.ground=Map.copyOf(ground);this.edges=List.copyOf(edges);
    }
    private void buildAdjacency(){
        for(var e:edges){if(e.ohms>=RemoteCableThermal.OPEN_R*.5)continue;adjacency.computeIfAbsent(e.a,k->new ArrayList<>()).add(e);adjacency.computeIfAbsent(e.b,k->new ArrayList<>()).add(e);}
    }
    // Multi-source shortest paths: all electrodes seed one Dijkstra traversal.
    private void compute(){
        buildAdjacency();var queue=new PriorityQueue<Visit>(Comparator.comparingDouble(Visit::ohms));
        for(var e:ground.entrySet())if(Double.isFinite(e.getValue())&&e.getValue()>0){distances.put(e.getKey(),e.getValue());queue.add(new Visit(e.getKey(),e.getValue()));}
        while(!queue.isEmpty()){
            var v=queue.remove();if(v.ohms>distances.getOrDefault(v.port,Double.POSITIVE_INFINITY))continue;
            for(var e:adjacency.getOrDefault(v.port,List.of())){
                var other=e.a.equals(v.port)?e.b:e.a;double d=v.ohms+e.ohms;
                if(d<distances.getOrDefault(other,Double.POSITIVE_INFINITY)){distances.put(other,d);queue.add(new Visit(other,d));}
            }
        }
    }
    OptionalDouble resistance(EmbeddedPermanentGrid.Terminal start){
        if(!computed){compute();computed=true;}
        var r=distances.get(start);return r==null?OptionalDouble.empty():OptionalDouble.of(r);
    }
    private boolean computed;
    static boolean passive(GridKind k){return k.bus()||k.junction()||k.compactConnector()||k.family==GridKind.ANCHOR||k.family==GridKind.POST||k.family==GridKind.SUSPENSION||k.family==GridKind.BUSHING;}
}
