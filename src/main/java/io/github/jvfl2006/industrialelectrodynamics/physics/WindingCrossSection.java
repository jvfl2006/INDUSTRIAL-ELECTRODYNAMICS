package io.github.jvfl2006.industrialelectrodynamics.physics;

import java.util.*;

/** Visual-only transverse footprint. Joined cells share an exact edge; only
 * exposed edges have a margin. Rectangles never overlap in their interiors. */
public final class WindingCrossSection {
    private WindingCrossSection(){}
    public record Cell(int u,int v){}
    public record Rect(double x,double z,double xx,double zz){}
    public static List<Rect> rectangles(Set<Cell> cells,double margin){
        if(cells.isEmpty()||!Double.isFinite(margin)||margin<0||margin>=8)throw new IllegalArgumentException("winding footprint");
        var ordered=new ArrayList<>(cells);
        ordered.sort(Comparator.comparingInt(Cell::v).thenComparingInt(Cell::u));
        var rows=new ArrayList<Rect>();
        for(var c:ordered){
            int u=c.u(),v=c.v();
            var r=new Rect(16.0*u+(cells.contains(new Cell(u-1,v))?0:margin),
                16.0*v+(cells.contains(new Cell(u,v-1))?0:margin),
                16.0*(u+1)-(cells.contains(new Cell(u+1,v))?0:margin),
                16.0*(v+1)-(cells.contains(new Cell(u,v+1))?0:margin));
            if(!rows.isEmpty()){
                var q=rows.get(rows.size()-1);
                if(q.xx()==r.x()&&q.z()==r.z()&&q.zz()==r.zz()){
                    rows.set(rows.size()-1,new Rect(q.x(),q.z(),r.xx(),q.zz()));continue;
                }
            }
            rows.add(r);
        }
        // Merge identical spans in neighboring rows, keeping regular large
        // winding volumes inexpensive to render.
        var out=new ArrayList<Rect>();
        record Span(double x,double xx,double edge){}
        var ends=new HashMap<Span,Integer>();
        for(var r:rows){
            var prior=ends.remove(new Span(r.x(),r.xx(),r.z()));
            if(prior!=null){
                var q=out.get(prior);
                var merged=new Rect(q.x(),q.z(),q.xx(),r.zz());
                out.set(prior,merged);ends.put(new Span(r.x(),r.xx(),r.zz()),prior);
            }else{
                ends.put(new Span(r.x(),r.xx(),r.zz()),out.size());out.add(r);
            }
        }
        return List.copyOf(out);
    }
}
