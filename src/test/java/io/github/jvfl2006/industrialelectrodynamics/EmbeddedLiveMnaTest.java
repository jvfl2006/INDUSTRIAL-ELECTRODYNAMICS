package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;
import org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion;
import static org.junit.jupiter.api.Assertions.*;

class EmbeddedLiveMnaTest {
    private static final class Circuit implements AutoCloseable {
        final ElectricalNetwork n;
        final FloatingNode a=new FloatingNode(),b=new FloatingNode(),c=new FloatingNode();
        final VoltageSourceCoupling src=new VoltageSourceCoupling(a,b,.25f,0);
        final ElectricWire resistor=new ElectricWire(10,a,c);
        final TrapezoidalReactiveWire cap=new TrapezoidalReactiveWire(ReactiveCompanion.Kind.CAPACITOR,.002,.1,ReactiveCompanion.State.ZERO,c,b);
        final TrapezoidalReactiveWire coil=new TrapezoidalReactiveWire(ReactiveCompanion.Kind.INDUCTOR,.02,.1,ReactiveCompanion.State.ZERO,c,b);
        final PowerDiodeWire diode=new PowerDiodeWire(RectifierCircuit.INDUSTRIAL_DIODE,c,b);
        Circuit(boolean embedded){
            n=embedded?new ElectricalNetwork(true,EmbeddedLiveMna::new):new ElectricalNetwork(true);
            n.addNodes(a,b,c);n.addNode(src);n.addWire(resistor);n.addWire(cap);n.addWire(coil);n.addWire(diode);
            n.setPrecision(1e-7f,1e-14f,1e-6f,.99f);
        }
        public void close(){n.cleanup();}
    }
    private static void near(double a,double b){
        assertTrue(Double.isFinite(a)&&Double.isFinite(b));
        assertEquals(a,b,Math.max(1e-6,Math.abs(a)*1e-7));
    }
    @Test void nativeEquipmentUsesEmbeddedMathWithoutChangingHooks(){
        try(var a=new Circuit(false);var b=new Circuit(true)){
            int settled=0;
            for(int t=0;t<80;t++){
                int multi=t<40?32:64;
                if(t==30){a.resistor.setResistance(20);b.resistor.setResistance(20);}
                a.n.prepare(multi);b.n.prepare(multi);
                for(int k=0;k<multi;k++){
                    double v=12*Math.sin(2*Math.PI*60*(t*.05+k*.05/multi));
                    a.src.setVoltage(v);b.src.setVoltage(v);
                    a.n.singleTick();b.n.singleTick();
                    assertEquals(a.n.isConverged(),b.n.isConverged());
                    if(a.n.isConverged()){
                        settled++;
                        near(a.resistor.current(),b.resistor.current());
                        near(a.cap.current(),b.cap.current());
                        near(a.coil.current(),b.coil.current());
                        near(a.diode.current(),b.diode.current());
                        near(a.cap.history().voltage(),b.cap.history().voltage());
                    }
                }
            }
            assertTrue(settled>3000);
        }
    }
}
