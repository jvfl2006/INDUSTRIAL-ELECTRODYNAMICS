package io.github.jvfl2006.industrialelectrodynamics.physics;

import java.util.*;

/** Reduced, passive virtual game modes. This is not a physical material
 * or field model: each mode has a separate approximate saturation state.
 * Only the winding-visible cycle subspace is retained. */
public final class GameCoupledCoreModes {
    public record Mode(double length,double area,List<Double> coefficients) {}
    private GameCoupledCoreModes(){}
    public static Optional<List<Mode>> reduce(int[] lanes,List<CoreReluctanceNetwork.Edge> edges,
            List<CoreReluctanceNetwork.Winding> windings){
        int n=lanes.length,m=edges.size(),k=windings.size();
        if(n<3||n>CoreMagnetics.MAX_SEGMENTS||m<n+1||m>3*n||k<2||k>16||
            Arrays.stream(lanes).anyMatch(v->v<1||v>CoreMagnetics.MAX_LANES))return Optional.empty();
        double[] g=new double[m];
        var seen=new HashSet<CoreReluctanceNetwork.Edge>();
        for(int i=0;i<m;i++){
            var e=edges.get(i);
            if(e.from()<0||e.to()>=n||e.from()>=e.to()||!seen.add(e))return Optional.empty();
            g[i]=2.0/(1.0/lanes[e.from()]+1.0/lanes[e.to()]);
        }
        var basis=new ArrayList<double[]>();
        for(var w:windings){
            if(w.edge()<0||w.edge()>=m||Math.abs(w.direction())!=1)return Optional.empty();
            var edge=edges.get(w.edge());
            var potential=CoreReluctanceNetwork.potentials(n,edges,g,-1,edge.from(),edge.to());
            if(potential==null)return Optional.empty();
            var f=new double[m];
            for(int i=0;i<m;i++){
                var e=edges.get(i);
                f[i]=g[w.edge()]*((i==w.edge()?1:0)-g[i]*(potential[e.from()]-potential[e.to()]));
            }
            // Two-pass weighted Gram-Schmidt avoids spurious near-null modes.
            double original=dot(f,f,g);
            if(!Double.isFinite(original)||original<1e-12)return Optional.empty();
            for(int pass=0;pass<2;pass++)for(var u:basis){
                double projection=dot(f,u,g);
                for(int i=0;i<m;i++)f[i]-=projection*u[i];
            }
            double norm=dot(f,f,g);
            if(norm<=original*1e-12)continue;
            if(!Double.isFinite(norm))return Optional.empty();
            for(int i=0;i<m;i++)f[i]/=Math.sqrt(norm);
            basis.add(f);
        }
        if(basis.size()<2)return Optional.empty();
        var result=new ArrayList<Mode>();
        for(var f:basis){
            double[] out=new double[n];
            for(int i=0;i<m;i++){
                var e=edges.get(i);
                if(f[i]>0)out[e.from()]+=f[i];else out[e.to()]-=f[i];
            }
            double scale=Arrays.stream(out).max().orElse(0);
            if(!Double.isFinite(scale)||scale<1e-12)return Optional.empty();
            double length=1/(scale*scale),area=CoreMagnetics.MAX_LANES;
            for(int i=0;i<n;i++)if(out[i]>1e-10)area=Math.min(area,lanes[i]*scale/out[i]);
            if(length<1.0/CoreMagnetics.MAX_LANES||length>CoreMagnetics.MAX_SEGMENTS||
                !Double.isFinite(area)||area<1-1e-10)return Optional.empty();
            var coefficients=new ArrayList<Double>();
            for(var w:windings){
                double c=f[w.edge()]*w.direction()/scale;
                coefficients.add(Math.abs(c)<1e-8?0.0:Math.max(-1,Math.min(1,c)));
            }
            result.add(new Mode(length,Math.max(1,area),List.copyOf(coefficients)));
        }
        for(int i=0;i<k;i++){
            boolean visible=false;for(var mode:result)visible|=mode.coefficients().get(i)!=0;
            if(!visible)return Optional.empty();
        }
        return Optional.of(List.copyOf(result));
    }
    private static double dot(double[] a,double[] b,double[] g){
        double sum=0;for(int i=0;i<a.length;i++)sum+=a[i]*b[i]/g[i];return sum;
    }
}
