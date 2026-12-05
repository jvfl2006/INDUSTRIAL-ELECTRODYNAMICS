package io.github.jvfl2006.industrialelectrodynamics;

import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.VoltageSourceCoupling;
import static org.junit.jupiter.api.Assertions.*;

class EmbeddedDM300ProbeCircuitAuditTest {
    private static FloatingNode node(ElectricalNetwork n){var x=new FloatingNode();n.addNode(x);return x;}
    private static void run(ElectricalNetwork n,int ticks){for(int j=0;j<ticks;j++){n.calculate(64);assertTrue(n.isConverged());}}
    @Test void ohmsUsesActualNetworkAndCorrectPolarity(){
        for(double r:new double[]{10,100,10000}){
            var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
            n.addWire(new ElectricWire(1,b,null));n.addWire(new ElectricWire(r,a,b));
            var probe=new EmbeddedDM300Probe.Branch(a,b,DM300Mode.OHMS);n.addWire(probe);n.warmUp(-1);
            run(n,40);var reading=probe.result();assertEquals("TEST OK",reading.status());assertEquals(r,reading.value(),r*.001);
            assertTrue(reading.amps()>0);
        }
    }
    @Test void energizedResistanceTestRefusesExcitation(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
        var s=new VoltageSourceCoupling(a,b,0,24);n.addNode(s);s.setVoltage(24);
        var probe=new EmbeddedDM300Probe.Branch(a,b,DM300Mode.OHMS);n.addWire(probe);n.warmUp(-1);run(n,12);
        assertEquals("LIVE",probe.fault());assertTrue(probe.failed());assertTrue(probe.getResistance()>=1e12);
    }
    @Test void voltageBurdenIsTenMegohms(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
        var s=new VoltageSourceCoupling(a,b,0,24);n.addNode(s);s.setVoltage(24);
        var probe=new EmbeddedDM300Probe.Branch(a,b,DM300Mode.DCV);n.addWire(probe);n.warmUp(-1);run(n,4);
        assertEquals(10e6,probe.getResistance(),1e-8);assertEquals(2.4e-6,probe.amps(),1e-9);
    }
    @Test void shuntConductsOnlyAfterPrecheck(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);var x=node(n);
        var s=new VoltageSourceCoupling(a,b,0,12);n.addNode(s);s.setVoltage(12);
        n.addWire(new ElectricWire(10,a,x));var probe=new EmbeddedDM300Probe.Branch(x,b,DM300Mode.SHUNT_DC);n.addWire(probe);n.warmUp(-1);run(n,16);
        assertTrue(probe.ready());assertFalse(probe.failed());assertEquals(12/10.005,probe.amps(),.001);
    }
}
