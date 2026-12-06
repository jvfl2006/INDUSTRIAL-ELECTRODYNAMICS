package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.Kind;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.State;
import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import static org.junit.jupiter.api.Assertions.*;

class InductorShutdownTest {
    private static FloatingNode node(ElectricalNetwork n) {
        var x=new FloatingNode();n.addNode(x);return x;
    }
    @Test void openInverterOutputDoesNotSustainTrapezoidalRinging() {
        var n=new ElectricalNetwork(true);
        var a=node(n);var neutral=node(n);var mid=node(n);
        n.addWire(new ElectricWire(1,neutral,null));
        var port=new EmbeddedInverterPortWire(a,neutral);n.addWire(port);
        n.addWire(new ElectricWire(100,a,mid));
        var l=new EmbeddedTrapezoidalReactiveWire(Kind.INDUCTOR,.1,.01,State.ZERO,mid,neutral,true);
        n.addWire(l);
        n.warmUp(-1);
        port.configure(127,.05,160);
        for(int k=0;k<4;k++)n.calculate(64);
        assertTrue(n.isConverged());
        assertEquals(127/100.06,l.current(),.002);
        port.configure(0,.05,0);
        for(int k=0;k<4;k++)n.calculate(64);
        assertTrue(n.isConverged());
        assertEquals(0,a.getVoltage()-neutral.getVoltage(),.001);
        assertEquals(0,l.history().current(),1e-6);
        assertEquals(0,l.history().voltage(),.001);
    }
}
