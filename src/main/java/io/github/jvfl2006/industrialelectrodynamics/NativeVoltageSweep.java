package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.VoltageWindow;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;

/** Bounded, aligned converged samples for native arc inception. No absolute
 * voltage is made meaningful for a floating island by this history alone. */
final class NativeVoltageSweep {
    private static final int MAX_NODES=4096,MAX_SAMPLES=64;
    private final Map<EmbeddedPermanentGrid.Terminal,double[]> traces=new LinkedHashMap<>();
    private int stride,step,count;
    void begin(Collection<EmbeddedPermanentGrid.Terminal> wanted,int substeps){
        step=count=0;stride=Math.max(1,(substeps+MAX_SAMPLES-1)/MAX_SAMPLES);
        // The active set is usually unchanged. Reuse the bounded sample buffers;
        // count=0 prevents any previous interval from being observed.
        if(wanted.size()<=MAX_NODES&&wanted.size()==traces.size()){
            var prior=traces.keySet().iterator();boolean same=true;
            for(var terminal:wanted)if(!prior.next().equals(terminal)){same=false;break;}
            if(same)return;
        }
        var next=new LinkedHashMap<EmbeddedPermanentGrid.Terminal,double[]>();
        for(var terminal:wanted){
            if(next.size()>=MAX_NODES)break;
            if(next.containsKey(terminal))continue;
            var previous=traces.get(terminal);
            next.put(terminal,previous==null?new double[MAX_SAMPLES]:previous);
        }
        traces.clear();traces.putAll(next);
    }
    void sample(Map<EmbeddedPermanentGrid.Terminal,IElectricNode> nodes,boolean converged){
        if(step++%stride!=0||!converged||count>=MAX_SAMPLES)return;
        for(var e:traces.entrySet())e.getValue()[count]=nodes.get(e.getKey()).getVoltage();
        count++;
    }
    double peak(EmbeddedPermanentGrid.Terminal a,EmbeddedPermanentGrid.Terminal b,double instant){
        var x=traces.get(a);var y=b==null?null:traces.get(b);
        if(x==null||b!=null&&y==null)return instant;
        double p=VoltageWindow.peak(x,y,count);return Math.abs(p)>Math.abs(instant)?p:instant;
    }
    /** Snapshot only the populated samples, not the reusable owner buffers. */
    static final class Snapshot {
        private final Map<EmbeddedPermanentGrid.Terminal,double[]> samples;
        private final int count;
        private Snapshot(Map<EmbeddedPermanentGrid.Terminal,double[]> samples,int count){this.samples=Map.copyOf(samples);this.count=count;}
        double peak(EmbeddedPermanentGrid.Terminal a,EmbeddedPermanentGrid.Terminal b,double instant){
            var x=samples.get(a);var y=b==null?null:samples.get(b);
            if(x==null||b!=null&&y==null)return instant;
            double p=VoltageWindow.peak(x,y,count);return Math.abs(p)>Math.abs(instant)?p:instant;
        }
    }
    Snapshot freeze(){
        var copy=new HashMap<EmbeddedPermanentGrid.Terminal,double[]>();
        if(count>0)traces.forEach((terminal,trace)->copy.put(terminal,Arrays.copyOf(trace,count)));
        return new Snapshot(copy,count);
    }
    void clear(){traces.clear();count=0;}
}
