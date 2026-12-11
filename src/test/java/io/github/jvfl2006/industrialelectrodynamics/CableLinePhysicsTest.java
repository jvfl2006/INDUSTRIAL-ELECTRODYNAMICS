package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CableLinePhysicsTest{
 @Test void geometryAndStoredEnergyArePositive(){
  var p=CableLinePhysics.forCable(CableProfile.IED_ALUMINIUM_240,30);
  assertEquals(32.6e-6,p.inductanceH(),2e-6);assertEquals(308e-12,p.capacitanceF(),20e-12);
  assertTrue(p.energy(100,100000,100000)>0);
  var s=CableLinePhysics.forCable(CableProfile.IED_ALUMINIUM_240,60);assertEquals(2*p.inductanceH(),s.inductanceH(),1e-12);assertEquals(2*p.capacitanceF(),s.capacitanceF(),1e-18);
 }
 @Test void checkpointPreservesSignedCurrentAndVoltages(){
  var n=new ElectricalNetwork(true,true);var a=new FloatingNode();var b=new FloatingNode();n.addNode(a);n.addNode(b);
  var p=CableLinePhysics.forCable(CableProfile.IED_ALUMINIUM_240,30);
  var initial=new EmbeddedCableDynamics.State(-10,100,90,1,2,3);
  var line=new EmbeddedCableDynamics(p,.003,a,b,initial);line.bind(n);
  assertEquals(initial,line.state());assertEquals(initial,EmbeddedCableDynamics.State.load(initial.save()));
  line.restore(EmbeddedCableDynamics.State.ZERO);assertEquals(0,line.energy());n.cleanup();
 }
}
