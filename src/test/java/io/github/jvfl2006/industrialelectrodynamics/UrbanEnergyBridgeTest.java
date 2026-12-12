package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import net.minecraft.nbt.CompoundTag;
import static org.junit.jupiter.api.Assertions.*;
class UrbanEnergyBridgeTest{
 @Test void feeImportConservationAndSimulation(){
  var m=new UrbanEnergyBridge.Model(new CompoundTag());m.enabled=true;m.importMode=true;
  assertEquals(10000,m.exchange(20000,true,true,1));assertEquals(0,m.stored);
  assertEquals(10000,m.exchange(20000,true,false,1));assertEquals(9500,m.stored,1e-8);assertEquals(500,m.loss,1e-8);
  assertEquals(0,m.exchange(10000,true,false,1));assertEquals(0,m.exchange(10000,false,false,2));
  var restore=new UrbanEnergyBridge.Model(m.snapshot());assertEquals(9500,restore.stored,1e-8);assertEquals(0,restore.exchange(10000,true,false,1));assertEquals(10000,restore.exchange(10000,true,false,2));
  assertEquals(restore.inJ,restore.stored+restore.loss+restore.outJ,1e-7);
 }
 @Test void exportConsumesOnlyStoredEnergy(){
  var m=new UrbanEnergyBridge.Model(new CompoundTag());m.enabled=true;m.stored=125.7;
  assertEquals(125,m.exchange(10000,false,true,1));assertEquals(125.7,m.stored,1e-8);
  assertEquals(125,m.exchange(10000,false,false,1));assertEquals(.7,m.stored,1e-8);assertEquals(0,m.exchange(10000,false,false,2));
 }
}
