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
 @Test void nativeChannelMatchesReferenceIncludingReturnEnergyAndExtinction(){
  var ref=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();ref.addNode(a);ref.addNode(b);
  var src=new VoltageSourceCoupling(a,b,10,100000);ref.addNode(src);
  var own=new io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork(true);
  var x=new io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode();var y=new io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode();own.addNode(x);own.addNode(y);
  var nativeSource=new io.github.jvfl2006.industrialelectrodynamics.solverlab.VoltageSourceCoupling(x,y,10,100000);own.addNode(nativeSource);
  var gap=new ArcPhysics.Gap(1,.1,false,false,1);var arc=new ArcChannelWire(a,b,gap);var nativeArc=new EmbeddedArcChannelWire(x,y,gap);
  arc.returnResistance(100);nativeArc.returnResistance(100);ref.addWire(arc);own.addWire(nativeArc);
  ref.warmUp(-1);own.warmUp(-1);
  double total=0;
  try{
   for(int t=0;t<12;t++){
    if(t==5){src.setVoltage(0);nativeSource.setVoltage(0);}
    ref.calculate(64);own.calculate(64);
    assertEquals(ref.isConverged(),own.isConverged());assertEquals(arc.live(),nativeArc.live());
    double j=arc.drainJ(),ret=arc.drainReturnJ();total+=j+ret;
    assertEquals(j,nativeArc.drainJ(),Math.max(1e-6,Math.abs(j)*1e-7));
    assertEquals(ret,nativeArc.drainReturnJ(),Math.max(1e-6,Math.abs(ret)*1e-7));
   }
   assertTrue(total>0);assertFalse(nativeArc.live());
  }finally{ref.cleanup();own.cleanup();}
 }
}
