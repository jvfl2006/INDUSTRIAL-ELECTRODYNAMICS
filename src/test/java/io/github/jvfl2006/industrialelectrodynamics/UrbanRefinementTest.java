package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import net.minecraft.nbt.CompoundTag;
import static org.junit.jupiter.api.Assertions.*;
class UrbanRefinementTest{
 @Test void lampsNeedVoltageAndSodiumWarmsMoreSlowly(){
  var k=LabKind.URBAN_STREET_SODIUM;
  assertEquals(0,UrbanLighting.target(k,k.resistor.watts(),100,true,false));
  assertEquals(15,UrbanLighting.target(k,k.resistor.watts(),220,true,false));
  assertTrue(UrbanLighting.warm(k,0,15,.2)<UrbanLighting.warm(LabKind.URBAN_STREET_LED,0,15,.2));
  assertEquals(0,UrbanLighting.warm(k,15,0,.2));
 }
 @Test void transformerTripPersistsAndHotOilPreventsReset(){
  var m=new UrbanPoleTransformer.Model(UrbanPoleTransformer.Rating.THREE,new CompoundTag());m.tripped=true;m.oilC=95;
  var restored=new UrbanPoleTransformer.Model(m.rating,m.snapshot());assertTrue(restored.tripped);assertEquals(95,restored.oilC);
  var reset=new CompoundTag();reset.putBoolean("reset",true);assertThrows(IllegalArgumentException.class,()->restored.configurePanel(reset));
  restored.oilC=50;restored.configurePanel(reset);assertFalse(restored.tripped);
 }
}
