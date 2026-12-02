package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EntityExposureStateTest {
 @Test void aggregationAndRecovery(){
  var s=new EntityExposureState();s.add(4,3);s.add(6,2);var f=s.tick(true);assertEquals(10,f.electrical(),1e-9);assertEquals(5,f.thermal(),1e-9);assertEquals(15,f.damage(),1e-6);
  var g=s.tick(true);assertEquals(0,g.damage());assertTrue(g.electrical()<f.electrical());assertTrue(g.thermal()<f.thermal());
  for(int i=0;i<1000;i++)s.tick(true);assertTrue(s.idle());
 }
 @Test void sustainedStateAndFiniteBounds(){
  var s=new EntityExposureState();for(int i=0;i<100;i++){s.add(100,100);var f=s.tick(true);assertTrue(f.electrical()<=100&&f.thermal()<=100&&f.damage()<=40);}
  var f=s.tick(true);assertTrue(f.smoke());assertEquals(0,f.damage());
 }
 @Test void noInvalidOrDuplicatedDamage(){
  var s=new EntityExposureState();s.add(Double.NaN,-1);assertEquals(0,s.tick(true).damage());s.add(5,0);assertEquals(0,s.tick(false).damage());assertEquals(0,s.tick(true).damage());
 }
}
