package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ProtectionLogic.*;
import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import static org.junit.jupiter.api.Assertions.*;

class ProtectionCircuitTest {
    private FloatingNode node(ElectricalNetwork n){var x=new FloatingNode();n.addNode(x);return x;}
    @Test void differentialMeasuresActualCurrentReturningOutsideItsZone(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);var loadA=node(n);var loadB=node(n);
        var src=new VoltageSourceCoupling(a,b,0,220);n.addNode(src);
        var phase=new ElectricWire(.001,a,loadA);var neutral=new ElectricWire(.001,b,loadB);
        n.addWire(phase);n.addWire(neutral);n.addWire(new ElectricWire(22,loadA,loadB));n.warmUp(-1);
        var m=new Monitor(Mode.DIFFERENTIAL,2);
        n.calculate(1);assertTrue(n.isConverged());
        for(int j=0;j<512;j++)m.sample(Settings.DEFAULT,new double[]{220,0},new double[]{phase.current(),neutral.current()},1d/1280,true);
        assertEquals(Cause.NONE,m.cause());
        // Actual bypass branch models a leakage path outside the return contact.
        n.addWire(new ElectricWire(2200,loadA,b));n.warmUp(-1);n.calculate(1);assertTrue(n.isConverged());
        double residual=Math.abs(phase.current()+neutral.current());assertEquals(.1,residual,.001);
        for(int j=0;j<512;j++)m.sample(Settings.DEFAULT,new double[]{220,0},new double[]{phase.current(),neutral.current()},1d/1280,true);
        assertEquals(Cause.LEAKAGE,m.cause());
    }
    @Test void surgeClampUsesFiniteSourceImpedanceAndWorksBothPolarities(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);var bus=node(n);
        var src=new VoltageSourceCoupling(a,b,0,0);n.addNode(src);n.addWire(new ElectricWire(10,a,bus));
        var model=new SurgeClamp(400,.2,1e-8,2000);
        var clamp=new EmbeddedSurgeClampWire(model,bus,b);n.addWire(clamp);n.warmUp(-1);
        for(double volts:new double[]{300,1000,-1000,-300,0}){
            src.setVoltage(volts);n.calculate(1);assertTrue(n.isConverged());
            double v=bus.getVoltage()-b.getVoltage();
            double expected=Math.abs(volts)<=400?volts:Math.copySign(400+(Math.abs(volts)-400)*.2/10.2,volts);
            assertEquals(expected,v,.001);assertTrue(clamp.internalPower()>=-1e-8);
        }
    }
}
