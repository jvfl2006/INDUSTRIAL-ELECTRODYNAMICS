package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class UniversalArcTest {
 @Test void voltageAndActualDistanceNotNameplate(){
  for(double rating:new double[]{36e3,145e3,550e3}){var gap=new ArcPhysics.Gap(rating,4,false,false,1);assertFalse(ArcPhysics.canStrike(24,gap));assertTrue(ArcPhysics.canStrike(2100e3,gap));}
 }
 @Test void longLowVoltageArcExtinguishesEvenWithCurrent(){
  var c=new ArcPhysics.Channel();c.strike();var g=new ArcPhysics.Gap(550e3,4,false,false,1);
  for(int i=0;i<20;i++)c.sample(24,445,.001,g);assertFalse(c.active());assertEquals(GridProtection.OPEN_R,c.resistance(g));
 }
 @Test void powerLossAndSeparationExtinguish(){
  var c=new ArcPhysics.Channel();c.strike();var near=new ArcPhysics.Gap(145e3,.5,false,false,1);
  for(int i=0;i<20;i++)c.sample(5000,10,.001,near);assertTrue(c.active());
  var far=new ArcPhysics.Gap(145e3,5,false,false,1);for(int i=0;i<20;i++)c.sample(5000,10,.001,far);assertFalse(c.active());
  c.strike();for(int i=0;i<20;i++)c.sample(0,0,.001,near);assertFalse(c.active());
 }
 @Test void sharedAirBreakdownAndWetness(){
  var dry=new ArcPhysics.Gap(36e3,1,false,false,1);
  var wet=new ArcPhysics.Gap(550e3,1,true,false,1);
  assertFalse(ArcPhysics.canStrike(125000,dry));assertFalse(ArcPhysics.canStrike(99000,wet));assertTrue(ArcPhysics.canStrike(125000,wet));
  assertEquals(ArcPhysics.canStrike(125000,wet),GridProtection.flashover(125000,36e3,1,true));
 }
 @Test void calibratedFieldAndZeroCrossing(){
  assertEquals(500000,DischargeDynamics.airInception(1,false,1));assertEquals(100000,DischargeDynamics.airInception(1,true,1));
  var g=new ArcPhysics.Gap(145000,1,false,false,1);var c=new ArcPhysics.Channel();c.strike();for(int j=0;j<10;j++)c.sample(5000,10,.001,g);assertTrue(c.active());c.sample(-5000,-10,.001,g);assertFalse(c.active());assertFalse(ArcPhysics.canStrike(30000,g));
 }
 @Test void geometry(){assertEquals(.001,SwitchArcGeometry.gap(7,1,true));assertEquals(7*(1-Math.cos(Math.toRadians(65))),SwitchArcGeometry.gap(7,0,true),1e-10);}
}
