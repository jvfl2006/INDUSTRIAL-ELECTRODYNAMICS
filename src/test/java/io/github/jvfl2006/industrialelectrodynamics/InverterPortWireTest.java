package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.VoltageSourceCoupling;
import static org.junit.jupiter.api.Assertions.*;
class InverterPortWireTest {
    private FloatingNode node(ElectricalNetwork n){var x=new FloatingNode();n.addNode(x);return x;}
    @Test void boundedResistiveLoadAndDisabledOutput(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
        n.addWire(new ElectricWire(1,b,null));
        var w=new EmbeddedInverterPortWire(a,b);n.addWire(w);n.addWire(new ElectricWire(1,a,b));
        n.warmUp(-1);w.configure(100,.1,10);n.calculate(1);assertTrue(n.isConverged());
        assertEquals(10,a.getVoltage()-b.getVoltage(),1e-4);
        assertTrue(-w.internalPower()<=1000);
        w.configure(0,.1,0);n.calculate(1);assertTrue(n.isConverged());
        assertEquals(0,a.getVoltage()-b.getVoltage(),1e-6);
    }
    @Test void openAndLoadedSinusoidalOutput(){
        for(int phases:new int[]{1,3}){
            var n=new ElectricalNetwork(true);var neutral=node(n);
            n.addWire(new ElectricWire(1,neutral,null));
            var ports=new EmbeddedInverterPortWire[phases];var nodes=new FloatingNode[phases];
            for(int j=0;j<phases;j++){nodes[j]=node(n);ports[j]=new EmbeddedInverterPortWire(nodes[j],neutral);n.addWire(ports[j]);n.addWire(new ElectricWire(1e7,nodes[j],neutral));}
            n.warmUp(-1);
            for(int k=0;k<64;k++){
                for(int j=0;j<phases;j++)ports[j].configure(127*Math.sqrt(2)*Math.sin(k*2*Math.PI/25.6-j*2*Math.PI/3),.05,10);
                n.calculate(1);assertTrue(n.isConverged(),"open output at sample "+k);
                for(int j=0;j<phases;j++)assertEquals(127*Math.sqrt(2)*Math.sin(k*2*Math.PI/25.6-j*2*Math.PI/3),nodes[j].getVoltage()-neutral.getVoltage(),.01);
            }
            for(int j=0;j<phases;j++)n.addWire(new ElectricWire(100,nodes[j],neutral));
            n.warmUp(-1);
            for(int k=0;k<64;k++){
                for(int j=0;j<phases;j++)ports[j].configure(127*Math.sqrt(2)*Math.sin(k*2*Math.PI/25.6-j*2*Math.PI/3),.05,10);
                n.calculate(1);assertTrue(n.isConverged(),"loaded output at sample "+k);
                for(int j=0;j<phases;j++)assertEquals(127*Math.sqrt(2)*Math.sin(k*2*Math.PI/25.6-j*2*Math.PI/3)*100/100.05,nodes[j].getVoltage()-neutral.getVoltage(),.03);
            }
        }
    }
    @Test void nativeCurrentLimitKneeConvergesWithoutChangingPhysicalLaw(){
        for(double target:new double[]{40000,-40000}){
            var n=new ElectricalNetwork(true,true);var a=node(n);var b=node(n);
            n.addWire(new ElectricWire(1,b,null));
            var w=new EmbeddedInverterPortWire(a,b){
                @Override public boolean safeguardedNewton(){return true;}
            };n.addWire(w);
            double limit=800*Math.sqrt(2),r=.5,leak=io.github.jvfl2006.industrialelectrodynamics.physics.AveragedInverterPort.LEAK;
            // Resistive load just on either side of the current limit; chord
            // iteration is ill conditioned here despite a unique solution.
            double knee=(Math.abs(target)-r*limit)/limit;
            var load=new ElectricWire(knee,a,b);n.addWire(load);
            n.warmUp(-1);
            for(double factor:new double[]{.98,.999,1.001,1.02,.9999,1.0001,.95,1.05}){
                double rl=knee*factor;load.setResistance(rl);
                w.configure(target,r,limit);n.calculate(1);
                assertTrue(n.lastSolveValid(),"current knee "+target+" "+factor+" residual "+n.lastSolveResidual());
                double expected=Math.copySign(Math.min(Math.abs(target)/(1+r*(1/rl+leak)),limit/(1/rl+leak)),target);
                assertEquals(expected,a.getVoltage()-b.getVoltage(),.1);
                assertTrue(Math.abs(w.orientedCurrent())<=limit+.01);
            }
        }
    }
    @Test void externalSourceCannotForceUnlimitedExport(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
        var v=new VoltageSourceCoupling(a,b,0,0);n.addNode(v);
        var w=new EmbeddedInverterPortWire(a,b);n.addWire(w);n.warmUp(-1);
        for(int external:new int[]{-1000,-50,0,50,100,1000}){
            v.setVoltage(external);w.configure(100,.1,10);n.calculate(1);
            assertTrue(n.isConverged());assertTrue(-w.internalPower()<=1000.00001);
        }
    }
}
