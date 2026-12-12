package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class UrbanLightingTest{
 @Test void passiveRatingsAndBrightness(){
  int count=0;
  for(var k:LabKind.values())if(k.luminaire()){
   count++;var p=k.resistor;
   assertEquals(p.watts(),p.volts()*p.volts()/p.defaultOhms(),1e-8);
   assertEquals(0,UrbanLighting.light(0,p.watts(),UrbanLighting.maximum(k),true));
   assertEquals(0,UrbanLighting.light(p.watts(),p.watts(),UrbanLighting.maximum(k),false));
   assertEquals(UrbanLighting.maximum(k),UrbanLighting.light(p.watts(),p.watts(),UrbanLighting.maximum(k),true));
   assertEquals(0,UrbanLighting.light(Double.NaN,p.watts(),15,true));
   assertTrue(UrbanLighting.light(p.watts()*.25,p.watts(),15,true)<UrbanLighting.light(p.watts(),p.watts(),15,true));
  }
  assertEquals(6,count);
 }
 @Test void revisedNominalLoadAndLegacyCheckpointMigration(){
  var expected=java.util.Map.of(LabKind.URBAN_STREET_LED,600.0,LabKind.URBAN_STREET_SODIUM,1000.0,LabKind.URBAN_FLOODLIGHT,3000.0,LabKind.URBAN_HIGH_BAY,1500.0,LabKind.URBAN_CEILING_LED,60.0,LabKind.URBAN_TUBE_LIGHT,180.0);
  var legacy=java.util.Map.of(LabKind.URBAN_STREET_LED,100.0,LabKind.URBAN_STREET_SODIUM,150.0,LabKind.URBAN_FLOODLIGHT,400.0,LabKind.URBAN_HIGH_BAY,200.0,LabKind.URBAN_CEILING_LED,24.0,LabKind.URBAN_TUBE_LIGHT,72.0);
  for(var entry:expected.entrySet()){
   var k=entry.getKey();double watts=entry.getValue(),r=220.0*220/watts;
   assertEquals(watts,k.resistor.watts(),1e-9);
   assertEquals(watts/220,k.resistor.amps(),1e-9);
   var root=new net.minecraft.nbt.CompoundTag();var state=new net.minecraft.nbt.CompoundTag();
   state.putDouble("resistance",220.0*220/legacy.get(k));state.putDouble("temperature",40);
   state.putDouble("dissipated",1234);state.putDouble("damage",.2);state.putBoolean("failed",false);
   root.put("IEDDevice",state);
   var migrated=new EmbeddedPersistentGridDevice.Resistor(k,root);
   assertEquals(r,migrated.model.baseOhms(),1e-9);
   assertEquals(1234,migrated.model.heat().energy(),1e-9);
   assertEquals(.2,migrated.model.heat().damage(),1e-9);
   var restored=new EmbeddedPersistentGridDevice.Resistor(k,migrated.snapshot());
   assertEquals(r,restored.model.baseOhms(),1e-9);
   assertEquals(0,UrbanLighting.target(k,0,220,true,false));
   assertEquals(UrbanLighting.maximum(k),UrbanLighting.target(k,watts,220,true,false));
   var step=restored.model.begin();assertEquals(r,step.resistance(),1e-9);
   assertTrue(restored.model.finish(step,true,220,220/r,.05));
   assertEquals(watts*.05,restored.model.heat().energy()-1234,1e-6);
   state.putDouble("resistance",r*1.1);
   root.put("IEDDevice",state);
   assertThrows(IllegalArgumentException.class,()->new EmbeddedPersistentGridDevice.Resistor(k,root));
  }
 }
}
