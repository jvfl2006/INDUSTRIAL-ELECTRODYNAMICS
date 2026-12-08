package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.LightningGamePulse;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LightningGamePulseTest {
    @Test void finiteReservoirAndClosedLedger(){
        var p=LightningGamePulse.DIRECT;double v=p.peak(),work=0,heat=0;
        for(int k=0;k<128;k++){
            var s=LightningGamePulse.prepare(p,v,.05/128);double i=v/(s.resistance()+100);
            var r=LightningGamePulse.advance(p,s,100*i,i);v=r.voltage();work+=r.deliveredJ();heat+=r.dissipatedJ();
            assertTrue(Double.isFinite(v));assertTrue(r.dissipatedJ()>=0);
        }
        assertTrue(work>0);assertEquals(p.energy(),work+heat+.5*p.capacitance()*v*v,1e-5);
    }
    @Test void groundedPulseSurvivesNormalWarmupWithoutBypass(){
        var n=new ElectricalNetwork(true);var a=new FloatingNode();n.addNode(a);n.addWire(new ElectricWire(100,a,null));n.calculate(128);
        var p=LightningGamePulse.NEARBY;var pulse=new EmbeddedLightningPulseWire(a,null,p);n.addWire(pulse);n.setDirty();
        n.calculate(128);assertFalse(pulse.fault());assertTrue(pulse.deliveredJ()>0);
        assertEquals(p.energy(),pulse.deliveredJ()+pulse.dissipatedJ()+pulse.remainingJ(),1e-4);
        pulse.remove();n.setDirty();n.calculate(128);assertEquals(0,a.getVoltage(),1e-5);n.cleanup();
    }
    @Test void nativePortSuppliesPassiveCircuitAndStops(){
        var n=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();n.addNode(a);n.addNode(b);
        n.addWire(new ElectricWire(1,b,null));n.addWire(new ElectricWire(100,a,b));
        var p=LightningGamePulse.NEARBY;var pulse=new EmbeddedLightningPulseWire(a,b,p);n.addWire(pulse);n.warmUp(-1);
        n.calculate(128);assertFalse(pulse.fault());assertTrue(pulse.deliveredJ()>0);
        assertEquals(p.energy(),pulse.deliveredJ()+pulse.dissipatedJ()+pulse.remainingJ(),1e-4);
        pulse.remove();n.calculate(128);assertEquals(0,a.getVoltage()-b.getVoltage(),1e-5);n.cleanup();
    }
}
