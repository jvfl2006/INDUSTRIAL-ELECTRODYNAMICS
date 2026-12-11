package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class IndustrialThunderTest {
 @Test void continuousBlendAcrossFormerBoundaries(){
  assertEquals(0f,ArcAudioProfile.spark(.1));assertEquals(0f,ArcAudioProfile.spark(1));
  for(double boundary:new double[]{.055,.1,.2,.22,.5,1,1.65,2,2.6,3}){
   assertTrue(Math.abs(ArcAudioProfile.roar(boundary-.001,1000)-ArcAudioProfile.roar(boundary+.001,1000))<.01);
   assertTrue(Math.abs(ArcAudioProfile.plasma(boundary-.001)-ArcAudioProfile.plasma(boundary+.001))<.02);
  }
  assertTrue(ArcAudioProfile.roar(1.9,1000)>.1);
  assertTrue(ArcAudioProfile.scale(2,1e4)>ArcAudioProfile.scale(.1,1e4));
 }
 @Test void nearLongDischargeDominatesWithoutMutatingVolume(){
  assertEquals(0f,ArcAudioProfile.threat(.03,1,0));
  assertTrue(ArcAudioProfile.threat(2,1e6,0)>.99);
  assertEquals(0f,ArcAudioProfile.threat(2,1e6,96));
  assertFalse(ArcAudioProfile.thunderOnset(10,17));assertTrue(ArcAudioProfile.thunderOnset(10,18));
  float v=ArcAudioProfile.envelope(0,1);assertTrue(ArcAudioProfile.gain(v,.025f)<.026);
  for(int i=0;i<40;i++)v=ArcAudioProfile.envelope(v,0);
  assertEquals(1f,ArcAudioProfile.gain(v,.025f));
 }
}
