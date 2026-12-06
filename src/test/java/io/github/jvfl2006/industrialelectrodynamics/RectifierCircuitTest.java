package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.PowerDiode;
import io.github.jvfl2006.industrialelectrodynamics.physics.RectifierReference;
import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.VoltageSourceCoupling;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises Power Grid's actual Java MNA rather than a second hand-written solver. */
class RectifierCircuitTest {
    private static final class Rig {
        final ElectricalNetwork net=new ElectricalNetwork(true);
        // The solver anchors a floating source negative terminal, not either DC rail.
        final FloatingNode neutral=node(),pos=node(),neg=node();
        final FloatingNode[] ac;
        final VoltageSourceCoupling[] sources;
        final java.util.List<EmbeddedPowerDiodeWire> diodes;
        final ElectricWire load;
        Rig(int phases){
            ac=new FloatingNode[phases];sources=new VoltageSourceCoupling[phases];
            for(int j=0;j<phases;j++){
                ac[j]=node();
                sources[j]=new VoltageSourceCoupling(ac[j],neutral,0,0);
                net.addNode(sources[j]);
            }
            diodes=EmbeddedRectifierCircuit.bridge(EmbeddedRectifierCircuit.INDUSTRIAL_DIODE,pos,neg,ac);
            for(var d:diodes)net.addWire(d);
            load=new ElectricWire(100,pos,neg);net.addWire(load);
            net.warmUp(-1);
        }
        FloatingNode node(){var n=new FloatingNode();net.addNode(n);return n;}
        void solve(double... volts){
            for(int j=0;j<volts.length;j++)sources[j].setVoltage(volts[j]);
            net.calculate(1);
            assertTrue(net.isConverged(),"MNA did not converge");
            for(int j=0;j<volts.length;j++)assertEquals(volts[j],ac[j].getVoltage()-neutral.getVoltage(),1e-5);
            var expected=RectifierReference.solve(new PowerDiode(.8,.05,0),100,volts);
            assertEquals(expected.dcVolts(),pos.getVoltage()-neg.getVoltage(),.025);
            double input=0;
            for(int j=0;j<volts.length;j++)input-=volts[j]*sources[j].getCurrent();
            double loss=diodes.stream().mapToDouble(d->d.current()*d.potentialDifference()).sum();
            assertTrue(loss>=-1e-8);
            assertEquals(input,load.current()*load.potentialDifference()+loss,.1);
        }
    }
    @Test void singlePhasePolarityReversal(){
        var rig=new Rig(2);
        rig.solve(24,0);rig.solve(0,24);rig.solve(0,0);rig.solve(220,-220);
    }
    @Test void threePhaseCommutationAndLoss(){
        var rig=new Rig(3);
        for(int j=0;j<24;j++){
            double x=2*Math.PI*j/24;
            rig.solve(220*Math.sqrt(2)*Math.sin(x),
                220*Math.sqrt(2)*Math.sin(x-2*Math.PI/3),
                220*Math.sqrt(2)*Math.sin(x+2*Math.PI/3));
        }
        rig.solve(24,24,0);rig.solve(0,0,0);
    }
}
