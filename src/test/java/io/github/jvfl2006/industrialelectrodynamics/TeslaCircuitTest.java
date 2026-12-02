package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.junit.jupiter.api.Test;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;
import org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling;
import static org.junit.jupiter.api.Assertions.*;
class TeslaCircuitTest {
 private FloatingNode node(ElectricalNetwork n){var x=new FloatingNode();n.addNode(x);return x;}
 @Test void arcBranchUsesConvergedPassiveEnergy(){
  var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);var v=new VoltageSourceCoupling(a,b,0,0);n.addNode(v);v.setVoltage(600000);
  var w=new ArcChannelWire(a,b,new ArcPhysics.Gap(100,1,false,false,1));n.addWire(w);n.warmUp(-1);n.calculate(1);n.calculate(1);
  assertTrue(n.isConverged());assertTrue(w.current()*w.potentialDifference()>0);assertTrue(w.drainJ()>0);assertEquals(0,w.drainJ());
 }
 @Test void resonatorInputAndDischargeBudget(){
  var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);var v=new VoltageSourceCoupling(a,b,0,0);n.addNode(v);v.setVoltage(100);
  var c=new TeslaController(new TeslaController.Config(new TeslaResonator.Settings(1000,.9,1,.1,1),100,1,10000));
  var w=new TeslaInputWire(a,b,c);n.addWire(w);c.enable(true);w.demandW(20);n.warmUp(-1);
  double energy=0;for(int k=0;k<64;k++){n.calculate(1);assertTrue(n.isConverged());energy+=w.drainDischargeJ();}
  assertTrue(energy>0);assertTrue(w.state().storedJ()>=0);assertEquals(0,w.drainDischargeJ());c.enable(false);
  n.calculate(1);assertEquals(0,w.drainDischargeJ());
 }
}
