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
    LightningEarthPath(Collection<Edge> edges,Map<EmbeddedPermanentGrid.Terminal,Double> ground){
        this.ground=Map.copyOf(ground);
        for(var e:edges){if(e.ohms>=RemoteCableThermal.OPEN_R*.5)continue;adjacency.computeIfAbsent(e.a,k->new ArrayList<>()).add(e);adjacency.computeIfAbsent(e.b,k->new ArrayList<>()).add(e);}
    }
    OptionalDouble resistance(EmbeddedPermanentGrid.Terminal start){
        var queue=new PriorityQueue<Visit>(Comparator.comparingDouble(Visit::ohms));
        var best=new HashMap<EmbeddedPermanentGrid.Terminal,Double>();queue.add(new Visit(start,0));best.put(start,0.0);
        double result=Double.POSITIVE_INFINITY;
        while(!queue.isEmpty()){
            var v=queue.remove();if(v.ohms>best.getOrDefault(v.port,Double.POSITIVE_INFINITY)||v.ohms>=result)continue;
            var g=ground.get(v.port);if(g!=null&&Double.isFinite(g)&&g>0)result=Math.min(result,v.ohms+g);
            for(var e:adjacency.getOrDefault(v.port,List.of())){
                var other=e.a.equals(v.port)?e.b:e.a;double d=v.ohms+e.ohms;
                if(d<best.getOrDefault(other,Double.POSITIVE_INFINITY)&&d<result){best.put(other,d);queue.add(new Visit(other,d));}
            }
        }
        return Double.isFinite(result)?OptionalDouble.of(result):OptionalDouble.empty();
    }
    static boolean passive(GridKind k){return k.bus()||k.junction()||k.compactConnector()||k.family==GridKind.ANCHOR||k.family==GridKind.POST||k.family==GridKind.SUSPENSION||k.family==GridKind.BUSHING;}
}
