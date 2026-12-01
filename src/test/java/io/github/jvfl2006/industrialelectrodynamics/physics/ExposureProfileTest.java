package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ExposureProfileTest {
 @Test void equipmentConditionAndPath(){
  var bare=new ExposureProfile.Gear(0,0,0,0,false);var newGear=new ExposureProfile.Gear(1,0,0,0,false);var worn=new ExposureProfile.Gear(.4,0,0,0,false);var p=ContactPhysics.Path.HAND_GROUND;
  assertTrue(ExposureProfile.resistance(newGear,false,p,1)>ExposureProfile.resistance(worn,false,p,1));assertTrue(ExposureProfile.resistance(worn,false,p,1)>ExposureProfile.resistance(bare,false,p,1));
  assertEquals(ExposureProfile.resistance(bare,true,p,1),ExposureProfile.resistance(newGear,true,p,1));
 }
 @Test void budgetAndRfSpecificity(){
  var g=new ExposureProfile.Gear(0,0,.5,1,false);assertEquals(0,ExposureProfile.bodyShare(0,g,false,ContactPhysics.Path.HAND_HAND));
  assertTrue(ExposureProfile.bodyShare(100,g,false,ContactPhysics.Path.HAND_HAND)<=100);
  assertTrue(ExposureProfile.arcFactor(g,true)<ExposureProfile.arcFactor(g,false));assertTrue(ExposureProfile.arcFactor(g,true)>0);assertTrue(ExposureProfile.nativeFactor(g)>0);
 }
 @Test void invalidQualities(){var g=new ExposureProfile.Gear(Double.NaN,-1,2,Double.POSITIVE_INFINITY,false);assertEquals(0,g.hands());assertEquals(0,g.feet());assertEquals(1,g.thermal());assertEquals(0,g.continuity());}
}
