package io.github.jvfl2006.industrialelectrodynamics.physics;

import java.util.*;

/** Minecraft-only topology classification. Separate closed game cores connected
 * by structural bridge edges may have independent virtual histories. Overlapping
 * magnetic paths are deliberately not reduced to independent transformers. */
public final class GameCorePathGroups {
    public record Group(List<Integer> slots, CoreReluctanceNetwork.Geometry geometry) {}
    private GameCorePathGroups() {}

    public static Optional<List<Group>> split(int[] lanes,List<CoreReluctanceNetwork.Edge> edges,
            List<CoreReluctanceNetwork.Winding> windings,boolean[] secondary) {
        int n=lanes.length;
        if(n<3||n>CoreMagnetics.MAX_SEGMENTS||edges.size()>3*n||windings.size()!=secondary.length
                ||windings.size()<4||windings.size()>16)return Optional.empty();
        var neighbors=new ArrayList<List<Integer>>();
        for(int i=0;i<n;i++)neighbors.add(new ArrayList<>());
        var seenEdges=new HashSet<CoreReluctanceNetwork.Edge>();
        for(int i=0;i<edges.size();i++){
            var e=edges.get(i);
            if(e.from()<0||e.to()>=n||e.from()>=e.to()||!seenEdges.add(e))return Optional.empty();
            neighbors.get(e.from()).add(i);neighbors.get(e.to()).add(i);
        }
        for(var w:windings)if(w.edge()<0||w.edge()>=edges.size()||Math.abs(w.direction())!=1)return Optional.empty();
        int[] entered=new int[n],low=new int[n],clock={0};
        boolean[] bridges=new boolean[edges.size()];
        visit(0,-1,edges,neighbors,entered,low,clock,bridges);
        if(clock[0]!=n)return Optional.empty();
        int[] component=new int[n];Arrays.fill(component,-1);
        var vertices=new ArrayList<List<Integer>>();
        for(int i=0;i<n;i++)if(component[i]<0){
            int group=vertices.size();var cells=new ArrayList<Integer>();var queue=new ArrayDeque<Integer>();
            queue.add(i);component[i]=group;
            while(!queue.isEmpty()){
                int v=queue.removeFirst();cells.add(v);
                for(int e:neighbors.get(v))if(!bridges[e]){
                    int w=other(edges.get(e),v);
                    if(component[w]<0){component[w]=group;queue.addLast(w);}
                }
            }
            cells.sort(Integer::compare);vertices.add(cells);
        }
        var result=new ArrayList<Group>();
        for(int c=0;c<vertices.size();c++){
            var cells=vertices.get(c);var slots=new ArrayList<Integer>();
            boolean primary=false,secondaryFound=false;
            for(int slot=0;slot<windings.size();slot++){
                int e=windings.get(slot).edge();
                if(bridges[e])return Optional.empty();
                if(component[edges.get(e).from()]==c){slots.add(slot);primary|=!secondary[slot];secondaryFound|=secondary[slot];}
            }
            if(cells.size()==1&&slots.isEmpty())continue;
            if(cells.size()<3||!primary||!secondaryFound)return Optional.empty();
            int[] index=new int[n],localLanes=new int[cells.size()],edgeIndex=new int[edges.size()];
            Arrays.fill(index,-1);Arrays.fill(edgeIndex,-1);
            for(int j=0;j<cells.size();j++){index[cells.get(j)]=j;localLanes[j]=lanes[cells.get(j)];}
            var localEdges=new ArrayList<CoreReluctanceNetwork.Edge>();
            for(int e=0;e<edges.size();e++){
                var edge=edges.get(e);
                if(!bridges[e]&&component[edge.from()]==c){
                    edgeIndex[e]=localEdges.size();
                    localEdges.add(new CoreReluctanceNetwork.Edge(index[edge.from()],index[edge.to()]));
                }
            }
            var localWindings=new ArrayList<CoreReluctanceNetwork.Winding>();
            for(int slot:slots){var w=windings.get(slot);localWindings.add(new CoreReluctanceNetwork.Winding(edgeIndex[w.edge()],w.direction()));}
            var geometry=CoreReluctanceNetwork.reduce(localLanes,localEdges,localWindings);
            if(geometry.isEmpty())return Optional.empty();
            result.add(new Group(List.copyOf(slots),geometry.get()));
        }
        result.sort(Comparator.comparingInt(g->g.slots().get(0)));
        return result.size()<2?Optional.empty():Optional.of(List.copyOf(result));
    }
    private static int other(CoreReluctanceNetwork.Edge e,int v){return e.from()==v?e.to():e.from();}
    private static void visit(int v,int parent,List<CoreReluctanceNetwork.Edge> edges,List<List<Integer>> neighbors,
            int[] entered,int[] low,int[] clock,boolean[] bridges){
        entered[v]=low[v]=++clock[0];
        for(int edge:neighbors.get(v)){
            if(edge==parent)continue;
            int w=other(edges.get(edge),v);
            if(entered[w]==0){
                visit(w,edge,edges,neighbors,entered,low,clock,bridges);
                low[v]=Math.min(low[v],low[w]);bridges[edge]=low[w]>entered[v];
            }else low[v]=Math.min(low[v],entered[w]);
        }
    }
}
