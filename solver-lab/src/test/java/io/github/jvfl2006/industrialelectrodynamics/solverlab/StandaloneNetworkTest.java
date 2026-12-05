package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StandaloneNetworkTest {
    @Test void sourceLoadAndResistanceChanges(){
        var net=new ElectricalNetwork(true);
        var a=new FloatingNode();var b=new FloatingNode();
        net.addNodes(a,b);
        var src=new VoltageSourceCoupling(a,b,.25f,120);
        var load=new ElectricWire(10,a,b);
        net.addNode(src);net.addWire(load);
        for(int t=0;t<10;t++)net.calculate(4);
        assertTrue(net.isConverged());
        assertEquals(120/1.025,load.potentialDifference(),1e-6);
        assertEquals(120/10.25,load.current(),1e-6);
        load.setResistance(20);
        for(int t=0;t<10;t++)net.calculate(4);
        assertEquals(120/20.25,load.current(),1e-6);
        src.remove();net.calculate(1);
        assertEquals(0,load.potentialDifference(),1e-6);
    }
    @Test void transformerAndMultistepLifecycle(){
        var n=new ElectricalNetwork(true);
        var p=new FloatingNode();var q=new FloatingNode();
        var s=new FloatingNode();var z=new FloatingNode();
        n.addNodes(p,q,s,z);
        n.addNode(new VoltageSourceCoupling(p,q,.1f,120));
        var tr=TransformerCoupling.create(.5f,.01f,p,q,s,z);
        n.addNode(tr);
        var load=new ElectricWire(20,s,z);n.addWire(load);
        for(int t=0;t<20;t++)n.calculate(8);
        assertTrue(n.isConverged());assertEquals(60,load.potentialDifference(),.3);
        assertEquals(8,n.getMultiTick());assertEquals(.05f/8,n.getDeltaTime(),0);
        tr.setRatio(1);
        for(int t=0;t<20;t++)n.calculate(8);
        assertTrue(n.isConverged());assertEquals(120,load.potentialDifference(),1.0);
    }
}
