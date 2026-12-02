package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EarthAndThermalTest {
 @Test void groundRequiresContinuousSupport(){
  assertEquals(0,EarthPath.quality(n->n==0?.6:0,n->false,n->true));
  assertEquals(.6,EarthPath.quality(n->n<3?.6:0,n->n==3,n->true));
  assertEquals(.6,EarthPath.quality(n->.6,n->false,n->true));
  assertEquals(0,EarthPath.quality(n->.6,n->false,n->false));
 }
 @Test void lossPartitionsExactly(){
  var s=new TeslaResonator.Settings(100,.9,1,.15,2);
  for(boolean on:new boolean[]{true,false}){var a=TeslaResonator.advance(s,30,20,3,.05,on);var l=TeslaLossPartition.of(s,30,20,.05,on,a.lossJ());
   assertTrue(l.internalJ()>=0&&l.externalJ()>=0);assertEquals(a.lossJ(),l.internalJ()+l.externalJ(),1e-9);
   assertEquals(50,a.storedJ()+a.dischargeJ()+l.internalJ()+l.externalJ(),1e-9);}
 }
 @Test void tunedNoLoadAndLoadedCoilStayBelowTrip(){
  var c=new TeslaController(new TeslaDesign(2,5,200,800,1).config(1));c.enable(true);double dt=.01;
  for(int i=0;i<18000;i++){double load=i<9000?0:8000;double watts=c.requestedInputW(load);c.sample(220,watts/220,dt,load*dt);assertEquals(TeslaController.Fault.NONE,c.fault());}
  assertTrue(c.snapshot().storedJ()>0);assertTrue(c.snapshot().heatJ()<c.config().heatLimitJ());
  assertEquals(c.reading().lossW(),c.internalW()+c.externalW(),1e-7);
 }
 @Test void detuningCostsMoreAndThermalDerating(){
  var c=new TeslaController(new TeslaDesign(2,5,200,800,1).config(1));c.restore(0,c.config().heatLimitJ()*.95,0,TeslaController.Fault.NONE);c.enable(true);
  assertTrue(c.requestedInputW(8000)<c.config().inputLimitW()*.3);
 }
}
