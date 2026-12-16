package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NativeVoltageSweepTest {
    @Test void reusedBuffersNeverExposePriorIntervalOrRemovedTerminals(){
        var a=new EmbeddedPermanentGrid.Terminal(new UUID(0,1),0);
        var b=new EmbeddedPermanentGrid.Terminal(new UUID(0,2),0);
        var c=new EmbeddedPermanentGrid.Terminal(new UUID(0,3),0);
        double[] values={100,-50,7};
        Map<EmbeddedPermanentGrid.Terminal,IElectricNode> nodes=Map.of(a,node(values,0),b,node(values,1),c,node(values,2));
        var sweep=new NativeVoltageSweep();
        sweep.begin(List.of(a,b),2);
        sweep.sample(nodes,true);
        assertEquals(150,sweep.peak(a,b,0),0);
        sweep.begin(List.of(a,b),4);
        assertEquals(2,sweep.peak(a,b,2),0);
        values[0]=4;values[1]=1;
        sweep.sample(nodes,false);
        assertEquals(0,sweep.peak(a,b,0),0);
        sweep.sample(nodes,true);
        assertEquals(3,sweep.peak(a,b,0),0);
        sweep.begin(List.of(c,a),1);
        sweep.sample(nodes,true);
        assertEquals(9,sweep.peak(a,b,9),0);
        assertEquals(3,sweep.peak(c,a,0),0);
        sweep.clear();assertEquals(8,sweep.peak(c,a,8),0);
    }
    private static FloatingNode node(double[] values,int index){
        return new FloatingNode(){@Override public double getVoltage(){return values[index];}};
    }
}
