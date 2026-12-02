package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.patryk3211.powergrid.electricity.sim.*;
import org.patryk3211.powergrid.electricity.sim.node.*;
class DischargeCircuitTest {
 @Test void passiveChannelDrawsSolvedEnergyAndDiesAtLowVoltage(){
  var net=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();net.addNode(a);net.addNode(b);
  var src=new VoltageSourceCoupling(a,b,10,100000);net.addNode(src);
  var arc=new ArcChannelWire(a,b,new ArcPhysics.Gap(1,.1,false,false,1));net.addWire(arc);net.warmUp(-1);
  for(int i=0;i<3;i++)net.calculate(64);assertTrue(net.isConverged());assertTrue(arc.drainJ()>0);
  src.setVoltage(0);for(int i=0;i<4;i++)net.calculate(64);assertFalse(arc.live());
 }
 @Test void insufficientVoltageCannotStartAnExternalArc(){
  var net=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();net.addNode(a);net.addNode(b);
  net.addNode(new VoltageSourceCoupling(a,b,1,24));var arc=new ArcChannelWire(a,b,new ArcPhysics.Gap(1,1,false,false,1));net.addWire(arc);net.warmUp(-1);
  for(int i=0;i<4;i++)net.calculate(64);assertEquals(0,arc.drainJ(),1e-12);assertFalse(arc.live());
 }
}
