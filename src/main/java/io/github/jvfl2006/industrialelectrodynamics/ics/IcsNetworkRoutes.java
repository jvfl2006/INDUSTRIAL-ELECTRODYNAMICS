package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Deterministic bounded routing through physical industrial data-cable nodes.
 * No teleportation, chunk loading, public radio broadcast or machine writes.
 * This pure-Java core can be tested without launching Minecraft.
 */
public final class IcsNetworkRoutes {
    public static final int MAX_NODES=512;
    public enum Status { CONNECTED, DISCONNECTED, UNLOADED, BUDGET_EXCEEDED }
    public record Node(int x,int y,int z){
        public Node offset(int dx,int dy,int dz){return new Node(x+dx,y+dy,z+dz);}
    }
    private static final int[][] ADJACENT={{0,0,1},{0,0,-1},{1,0,0},{-1,0,0},{0,1,0},{0,-1,0}};
    private IcsNetworkRoutes(){}

    /**
     * Path must start on a cable adjacent to controller and end at a cable
     * adjacent to the target. Neither endpoint counts as an implicit cable.
     */
    public static Status route(Node source,Node target,Predicate<Node> loaded,
                               Predicate<Node> isCable,int budget){
        Objects.requireNonNull(source);Objects.requireNonNull(target);
        Objects.requireNonNull(loaded);Objects.requireNonNull(isCable);
        if(budget<1||budget>MAX_NODES)throw new IllegalArgumentException("ICS route budget");
        if(!loaded.test(source)||!loaded.test(target))return Status.UNLOADED;
        var pending=new ArrayDeque<Node>();
        var visited=new HashSet<Node>();
        boolean sawUnloaded=false;
        for(int[] axis:ADJACENT){
            Node next=source.offset(axis[0],axis[1],axis[2]);
            if(!loaded.test(next)){sawUnloaded=true;continue;}
            if(isCable.test(next)&&visited.add(next))pending.addLast(next);
        }
        while(!pending.isEmpty()){
            Node current=pending.removeFirst();
            if(visited.size()>budget)return Status.BUDGET_EXCEEDED;
            for(int[] axis:ADJACENT){
                Node next=current.offset(axis[0],axis[1],axis[2]);
                if(next.equals(target))return Status.CONNECTED;
                if(next.equals(source)||visited.contains(next))continue;
                if(!loaded.test(next)){sawUnloaded=true;continue;}
                if(isCable.test(next) && visited.add(next))pending.addLast(next);
            }
        }
        return sawUnloaded?Status.UNLOADED:Status.DISCONNECTED;
    }
}
