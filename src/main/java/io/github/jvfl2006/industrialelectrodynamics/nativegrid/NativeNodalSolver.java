package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import java.util.*;

/** Sparse nodal LDL elimination for positive linear conductances.
 * One floating reference per connected island; no artificial earth leakage.
 * Factorization is reusable across AC substeps while resistances remain fixed. */
final class NativeNodalSolver {
    record Edge(int a,int b,double resistance){
        Edge{if(a==b||a<0||b<0||!Double.isFinite(resistance)||resistance<=0)throw new IllegalArgumentException("Invalid branch");}
    }
    private record Candidate(int index,int degree){}
    private record Row(int index,int[] neighbors,double[] off,double pivot){}
    private final int size;
    private final List<Row> rows=new ArrayList<>();
    private final boolean[] ground;
    NativeNodalSolver(int size,List<Edge> edges){
        this.size=size;ground=new boolean[size];
        var matrix=new ArrayList<Map<Integer,Double>>(size);
        for(int i=0;i<size;i++)matrix.add(new TreeMap<>());
        double[] diag=new double[size];
        for(var e:edges){
            double g=1/e.resistance;
            diag[e.a]+=g;diag[e.b]+=g;
            matrix.get(e.a).merge(e.b,-g,Double::sum);
            matrix.get(e.b).merge(e.a,-g,Double::sum);
        }
        boolean[] seen=new boolean[size];
        var queue=new ArrayDeque<Integer>();
        for(int i=0;i<size;i++)if(!seen[i]){
            ground[i]=true;seen[i]=true;queue.add(i);
            while(!queue.isEmpty()){
                int n=queue.removeFirst();
                for(int k:matrix.get(n).keySet())if(!seen[k]){seen[k]=true;queue.add(k);}
            }
        }
        for(int i=0;i<size;i++)if(ground[i]){
            for(int k:matrix.get(i).keySet())matrix.get(k).remove(i);
            matrix.get(i).clear();
        }
        var order=new PriorityQueue<Candidate>(Comparator.comparingInt(Candidate::degree).thenComparingInt(Candidate::index));
        boolean[] removed=ground.clone();
        for(int i=0;i<size;i++)if(!removed[i])order.add(new Candidate(i,matrix.get(i).size()));
        long fill=0;
        while(!order.isEmpty()){
            var c=order.remove();int i=c.index;
            var row=matrix.get(i);
            if(removed[i]||c.degree!=row.size())continue;
            double pivot=diag[i];
            if(!(pivot>0)||!Double.isFinite(pivot))throw new IllegalStateException("Singular native island");
            if(row.size()>512||(fill+=row.size())>2_000_000)throw new IllegalStateException("Native solver fill limit");
            int[] ids=new int[row.size()];double[] off=new double[ids.length];int p=0;
            for(var e:row.entrySet()){ids[p]=e.getKey();off[p++]=e.getValue();}
            rows.add(new Row(i,ids,off,pivot));removed[i]=true;
            for(int j=0;j<ids.length;j++){
                int a=ids[j];double x=off[j]/pivot;
                diag[a]-=x*off[j];matrix.get(a).remove(i);
                for(int k=j+1;k<ids.length;k++){
                    int b=ids[k];double delta=-x*off[k];
                    matrix.get(a).merge(b,delta,Double::sum);
                    matrix.get(b).merge(a,delta,Double::sum);
                }
            }
            for(int a:ids)order.add(new Candidate(a,matrix.get(a).size()));
            row.clear();
        }
    }
    double[] solve(double[] injection){
        if(injection.length!=size)throw new IllegalArgumentException("RHS size");
        double[] rhs=injection.clone(),v=new double[size];
        for(var r:rows)for(int j=0;j<r.neighbors.length;j++)
            rhs[r.neighbors[j]]-=r.off[j]/r.pivot*rhs[r.index];
        for(int i=rows.size()-1;i>=0;i--){
            var r=rows.get(i);double x=rhs[r.index];
            for(int j=0;j<r.neighbors.length;j++)x-=r.off[j]*v[r.neighbors[j]];
            v[r.index]=x/r.pivot;
            if(!Double.isFinite(v[r.index]))throw new IllegalStateException("Nonfinite native voltage");
        }
        return v;
    }
}
