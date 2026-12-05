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
        traces.clear();step=count=0;stride=Math.max(1,(substeps+MAX_SAMPLES-1)/MAX_SAMPLES);
        for(var terminal:wanted){if(traces.size()>=MAX_NODES)break;traces.put(terminal,new double[MAX_SAMPLES]);}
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
    void clear(){traces.clear();count=0;}
}
