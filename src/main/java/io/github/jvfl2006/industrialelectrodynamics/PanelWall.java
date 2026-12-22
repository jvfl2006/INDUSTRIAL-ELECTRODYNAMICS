package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
/** Pure geometry for a bounded, connected wall of game blocks. */
final class PanelWall {
    static final int RADIUS=7, SIDE=15, MAX=SIDE*SIDE;
    record Cell(int u,int v){
        Cell {
            if(Math.abs((long)u)>RADIUS||Math.abs((long)v)>RADIUS)throw new IllegalArgumentException("wall bounds");
        }
        int index(){return (v+RADIUS)*SIDE+u+RADIUS;}
        static Cell from(int i){
            if(i<0||i>=MAX)throw new IllegalArgumentException("cell");
            return new Cell(i%SIDE-RADIUS,i/SIDE-RADIUS);
        }
    }
    static BitSet connected(BitSet available){
        if(available.length()>MAX)throw new IllegalArgumentException("wall mask");
        BitSet seen=new BitSet(MAX);
        var queue=new ArrayDeque<Cell>();var origin=new Cell(0,0);
        if(!available.get(origin.index()))return seen;
        seen.set(origin.index());queue.add(origin);
        int[][] steps={{1,0},{-1,0},{0,1},{0,-1}};
        while(!queue.isEmpty()){
            var c=queue.remove();
            for(var step:steps){
                int u=c.u+step[0],v=c.v+step[1];
                if(Math.abs(u)>RADIUS||Math.abs(v)>RADIUS)continue;
                var n=new Cell(u,v);
                if(available.get(n.index())&&!seen.get(n.index())){seen.set(n.index());queue.add(n);}
            }
        }
        return seen;
    }
    static String coordinate(Cell cell){return String.valueOf((char)('A'+cell.u+RADIUS))+String.format(Locale.ROOT,"%02d",cell.v+RADIUS+1);}
}
