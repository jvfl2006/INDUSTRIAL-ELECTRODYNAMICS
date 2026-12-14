package io.github.jvfl2006.industrialelectrodynamics;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Real process-value filtering of the original eight-channel HBM ROR API. */
class IedRorBridgeTest {
 @BeforeAll static void bootstrap(){net.minecraft.server.Bootstrap.bootStrap();}

 @Test void rejectsUnmeasuredGridFieldsInsteadOfFabricatingMeasurements(){
  CompoundTag panel=new CompoundTag();
  panel.putString("kind","grid");
  panel.putBoolean("measured",false);
  panel.putDouble("vrms",1_000_000);
  panel.putDouble("irms",123);
  panel.putDouble("watts",456);
  panel.putBoolean("tripped",true);
  panel.putBoolean("closed",false);
  CompoundTag sample=IedRorBridge.numericSnapshot(panel);
  assertFalse(sample.contains("vrms"));
  assertFalse(sample.contains("irms"));
  assertFalse(sample.contains("watts"));
  assertEquals(1.0,sample.getDouble("tripped"));
  assertEquals(0.0,sample.getDouble("closed"));
  panel.putBoolean("measured",true);
  assertEquals(1_000_000.0,IedRorBridge.numericSnapshot(panel).getDouble("vrms"));
 }
 @Test void transformerSidesRespectIndependentAuthoritativeFlags(){
  CompoundTag panel=new CompoundTag();
  panel.putString("kind","transformer");
  panel.putBoolean("pmeasured",true);
  panel.putBoolean("smeasured",false);
  panel.putDouble("pv",240);
  panel.putDouble("pi",5);
  panel.putDouble("sv",10_000);
  panel.putDouble("si",1);
  var first=IedRorBridge.numericSnapshot(panel);
  assertEquals(240.0,first.getDouble("pv"));
  assertFalse(first.contains("sv"));
  assertFalse(first.contains("si"));
  panel.putBoolean("smeasured",true);
  assertEquals(10_000.0,IedRorBridge.numericSnapshot(panel).getDouble("sv"));
 }
 @Test void rejectsInternalAndNonFiniteMetrics(){
  var panel=new CompoundTag();
  panel.putString("kind","generator_ac");
  panel.putInt("revision",53243);
  panel.putInt("schema",12);
  panel.putString("fault","TRIPPED");
  panel.putDouble("rpm",1450.0);
  panel.putDouble("hz",50.0);
  panel.putDouble("bad",Double.NaN);
  var snap=IedRorBridge.numericSnapshot(panel);
  assertFalse(snap.contains("revision"));
  assertFalse(snap.contains("schema"));
  assertFalse(snap.contains("fault"));
  assertFalse(snap.contains("bad"));
  assertEquals(1450.0,snap.getDouble("rpm"));
  assertEquals(50.0,snap.getDouble("hz"));
 }
}
