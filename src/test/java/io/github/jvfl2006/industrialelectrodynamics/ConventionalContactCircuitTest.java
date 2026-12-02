package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.junit.jupiter.api.Test;
import org.patryk3211.powergrid.electricity.sim.*;
import org.patryk3211.powergrid.electricity.sim.node.*;
import static org.junit.jupiter.api.Assertions.*;
class ConventionalContactCircuitTest {
 @Test void referenceClosesPassiveLoad(){
  var n=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();var body=new FloatingNode();n.addNodes(a,b,body);
  var source=new VoltageSourceCoupling(a,b,0,0);n.addNode(source);source.setVoltage(100);
  var reference=new ElectricWire(2,b,null);n.addWire(reference);
  var touch=new ElectricWire(1000,a,body);var ground=new ElectricWire(1000,body,null);n.addWire(touch);n.addWire(ground);
  n.warmUp(-1);n.calculate(1);assertTrue(n.isConverged());
  assertTrue(touch.current()>0);assertEquals(touch.current(),ground.current(),1e-6);
  assertTrue(touch.internalPower()>0);
 }
 @Test void twoPolesNeedNoGround(){
  var n=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();var body=new FloatingNode();n.addNodes(a,b,body);
  var source=new VoltageSourceCoupling(a,b,0,0);n.addNode(source);source.setVoltage(100);
  var x=new ElectricWire(1000,a,body);var y=new ElectricWire(1000,body,b);n.addWire(x);n.addWire(y);
  n.warmUp(-1);n.calculate(1);assertTrue(n.isConverged());assertEquals(x.current(),y.current(),1e-6);assertTrue(x.internalPower()>0);
 }
}
