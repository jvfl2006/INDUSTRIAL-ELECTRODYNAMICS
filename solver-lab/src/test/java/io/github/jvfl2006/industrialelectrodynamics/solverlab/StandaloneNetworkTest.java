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
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(doubles = {
        24, 220, 380, 1_000, 13_800, 34_500, 46_000, 100_000, 138_000,
        500_000, 1_000_000, 1_200_000, 3_680_000, 5_000_000, 10_000_000,
        13_800_000, 15_000_000, 50_000_000, 100_000_000
    })
    void loadedSourceVoltageAndEnergy(double emf) {
        var net = new ElectricalNetwork(true);
        var a = new FloatingNode();
        var b = new FloatingNode();
        net.addNodes(a, b);
        var source = new VoltageSourceCoupling(a, b, 16f);
        source.setVoltage(emf);
        var load = new ElectricWire(1024, a, b);
        net.addNode(source);
        net.addWire(load);

        for (int tick = 0; tick < 10; tick++) net.calculate(4);
        assertTrue(net.isConverged());
        double expectedCurrent = emf / 1040;
        double volts = load.potentialDifference();
        double amps = load.current();
        assertEquals(expectedCurrent, amps, expectedCurrent * .001);
        assertEquals(expectedCurrent * 1024, volts, expectedCurrent * 1024 * .001);
        double delivered = -emf * source.getCurrent() * .05;
        double absorbed = (volts * amps + 16 * amps * amps) * .05;
        assertTrue(delivered > 0);
        assertEquals(delivered, absorbed, delivered * .005);
    }

    @Test void nativeGameClockPreservesTickDurationAcrossSubsteps(){
        var n=new ElectricalNetwork(true,true);
        var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        n.addNode(new VoltageSourceCoupling(a,b,.25f,24));n.addWire(new ElectricWire(10,a,b));
        try{
            for(int steps:new int[]{1,3,7,128,256}){
                n.calculate(steps);assertTrue(n.lastSolveValid());
                assertEquals(.05,n.getDeltaTime()*steps,1e-17);
            }
        }finally{n.cleanup();}
    }
    @Test void transformerCoefficientsDoNotNarrowToFloat(){
        // Small dimensionless coefficient regression; not equipment design.
        var p=new FloatingNode();var q=new FloatingNode();var s=new FloatingNode();var z=new FloatingNode();
        double ratio=1.0000000001,resistance=.1250000001;
        var tr=TransformerCoupling.create(ratio,resistance,p,q,s,z);
        assertEquals(ratio,tr.getRatio(),0);assertEquals(resistance,tr.getResistance(),0);
        tr.setRatio(1.0000000002);tr.setResistance(.1250000002);
        assertEquals(1.0000000002,tr.getRatio(),0);assertEquals(.1250000002,tr.getResistance(),0);
    }
    @Test void nativeOuterHookInvalidationIsAppliedBeforeSameSubstep(){
        var n=new ElectricalNetwork(true,true);
        var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        n.addNode(new VoltageSourceCoupling(a,b,1f,24));
        class Changing extends AbstractElectricWire implements IOuterHook{
            double g=.1;Changing(){super(a,b);}
            public double conductance(){return g;}
            public void preSolve(){if(g==.1){g=.2;n.setDirty();}}
            public void postUpperSolve(){}
        }
        var load=new Changing();n.addWire(load);
        try{n.calculate(1);assertTrue(n.lastSolveValid());assertEquals(4,load.current(),1e-6);}
        finally{n.cleanup();}
    }
    @Test void nativeGroundBranchUpdatesAndClearReuse(){
        var n=new ElectricalNetwork(true,true);var a=new FloatingNode();n.addNode(a);
        var source=new VoltageSourceCoupling(a,null,1f,24);var load=new ElectricWire(10,a,null);
        n.addNode(source);n.addWire(load);
        try{
            n.calculate(1);assertTrue(n.lastSolveValid());assertEquals(24d/11,load.current(),1e-6);
            load.setResistance(5);n.calculate(1);assertTrue(n.lastSolveValid());assertEquals(4,load.current(),1e-6);
            n.clear();var b=new FloatingNode();n.addNode(b);var passive=new ElectricWire(10,b,null);n.addWire(passive);n.calculate(1);
            assertTrue(n.lastSolveValid());assertEquals(0,passive.current(),1e-12);
        }finally{n.cleanup();}
    }
    @Test void nativeTransformerResistanceUpdateMatchesFreshAssembly(){
        var n=new ElectricalNetwork(true,true);var p=new FloatingNode();var q=new FloatingNode();var s=new FloatingNode();var z=new FloatingNode();
        n.addNodes(p,q,s,z);n.addNode(new VoltageSourceCoupling(p,q,1f,24));
        var tr=TransformerCoupling.create(2,.1,p,q,s,z);n.addNode(tr);var load=new ElectricWire(10,s,z);n.addWire(load);
        try{n.calculate(1);tr.setResistance(2);n.calculate(1);assertTrue(n.lastSolveValid());double incremental=load.current();n.setDirty();n.calculate(1);assertTrue(n.lastSolveValid());assertEquals(incremental,load.current(),1e-7);}
        finally{n.cleanup();}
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
