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
}
