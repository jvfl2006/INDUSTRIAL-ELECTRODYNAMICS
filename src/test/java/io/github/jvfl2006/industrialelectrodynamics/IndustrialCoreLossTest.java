package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class IndustrialCoreLossTest{
 @Test void referenceLaminationLossIsPassiveAndCorrect(){
  var model=new LaminatedCoreLoss(1000,250);double total=0;int samples=10000;double f=50,dt=1/f/samples;
  for(int j=0;j<samples;j++){double phase=2*Math.PI*j/samples;double flux=250*1.5*Math.sin(phase);double v=250*1.5*2*Math.PI*f*Math.cos(phase);double watts=model.watts(flux,v);assertTrue(watts>=0);total+=watts*dt;}
  assertEquals(1200,total*f,5);assertEquals(0,model.watts(100,0));
 }
 @Test void thermalGeometryFollowsRotorVolume(){
  var s=IndustrialCollectorThermal.forAssembly(1,0);var l=IndustrialCollectorThermal.forAssembly(0,8);assertTrue(l.capacityJPerK()>s.capacityJPerK());assertTrue(l.cool(100,1)<100);assertTrue(l.cool(100,1)>25);
 }
}
