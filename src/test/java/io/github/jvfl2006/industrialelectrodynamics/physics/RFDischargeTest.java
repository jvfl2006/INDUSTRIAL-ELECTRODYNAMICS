package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RFDischargeTest {
 @Test void continuousReachAndAbsoluteReserve(){
  assertEquals(0,RFDischarge.field(0));
  assertTrue(RFDischarge.field(1600)>RFDischarge.field(400));
  var c=new RFDischarge();double field=RFDischarge.field(1600);
  assertTrue(c.canStart(field,2.99,false));assertFalse(c.canStart(field,3.01,false));
  assertTrue(c.canStart(field,3.01,true));assertFalse(c.canStart(100,6.01,true));
 }
 @Test void modeTransitionsAndNoFreeEnergy(){
  var c=new RFDischarge();assertEquals(RFDischarge.Mode.CHARGING,RFDischarge.freeMode(0));
  assertEquals(RFDischarge.Mode.CORONA,RFDischarge.freeMode(.7));
  assertEquals(RFDischarge.Mode.STREAMER,RFDischarge.freeMode(1.2));
  c.select(RFDischarge.Mode.ARC,"A");assertEquals(0,c.demandW(1000,0,1,false,1));
  assertEquals(0,c.demandW(0,3,1,false,1));
  double demand=c.demandW(1000,3,1,false,1);
  var s=TeslaResonator.advance(new TeslaResonator.Settings(100,.9,1,.15,.5),0,0,demand*.05,.05,true);
  assertEquals(0,s.dischargeJ());assertEquals(0,s.storedJ());
 }
 @Test void channelMemoryDependsOnDeliveredEnergyAndIdentity(){
  var c=new RFDischarge();c.select(RFDischarge.Mode.ARC,"A");
  for(int i=0;i<4;i++)c.observe(100,.05);
  assertTrue(c.ionization()>.5);assertTrue(c.canHold(.85,1,false,"A"));assertFalse(c.canHold(.85,1,false,"B"));
  for(int i=0;i<8;i++)c.observe(0,.05);
  assertEquals(0,c.ionization());assertFalse(c.canHold(.85,1,false,"A"));
  c.observe(100,.05);c.select(RFDischarge.Mode.ARC,"B");assertEquals(0,c.ionization());
 }
 @Test void demandBoundedAndLedgerConserved(){
  var c=new RFDischarge();c.select(RFDischarge.Mode.ARC,"A");
  var cfg=new TeslaDesign(2,5,200,800,1).config(.25);
  double stored=0,dt=.05;
  for(int i=0;i<200;i++){
   double field=RFDischarge.field(stored);double demand=c.demandW(cfg.inputLimitW(),field,1,false,1);
   assertTrue(demand>=0&&demand<=cfg.inputLimitW());
   double in=i<100?cfg.inputLimitW()*dt:0;
   var s=TeslaResonator.advance(cfg.resonator(),stored,in,demand*dt,dt,true);
   assertEquals(stored+in,s.storedJ()+s.dischargeJ()+s.lossJ(),1e-8);
   c.observe(s.dischargeJ(),dt);stored=s.storedJ();
  }
 }
}
