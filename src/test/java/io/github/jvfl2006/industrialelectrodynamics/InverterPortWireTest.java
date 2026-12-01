package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;
import org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling;
import static org.junit.jupiter.api.Assertions.*;
class InverterPortWireTest {
    private FloatingNode node(ElectricalNetwork n){var x=new FloatingNode();n.addNode(x);return x;}
    @Test void boundedResistiveLoadAndDisabledOutput(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
        n.addWire(new ElectricWire(1,b,null));
        var w=new InverterPortWire(a,b);n.addWire(w);n.addWire(new ElectricWire(1,a,b));
        n.warmUp(-1);w.configure(100,.1,10);n.calculate(1);assertTrue(n.isConverged());
        assertEquals(10,a.getVoltage()-b.getVoltage(),1e-4);
        assertTrue(-w.internalPower()<=1000);
        w.configure(0,.1,0);n.calculate(1);assertTrue(n.isConverged());
        assertEquals(0,a.getVoltage()-b.getVoltage(),1e-6);
    }
    @Test void externalSourceCannotForceUnlimitedExport(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
        var v=new VoltageSourceCoupling(a,b,0,0);n.addNode(v);
        var w=new InverterPortWire(a,b);n.addWire(w);n.warmUp(-1);
        for(int external:new int[]{-1000,-50,0,50,100,1000}){
            v.setVoltage(external);w.configure(100,.1,10);n.calculate(1);
            assertTrue(n.isConverged());assertTrue(-w.internalPower()<=1000.00001);
        }
    }
}
