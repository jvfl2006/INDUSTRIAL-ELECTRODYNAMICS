package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanRenderPolicy.*;
final class LeviathanRenderPolicyTest {
 @Test void originalExteriorAndIndependentInspectionLod(){
  assertEquals(0,exterior(23*23,Quality.BALANCED));
  assertEquals(1,exterior(24*24,Quality.BALANCED));
  assertEquals(2,exterior(58*58,Quality.BALANCED));
  assertEquals(0,interior(15*15,true,false,Quality.BALANCED));
  assertEquals(1,interior(16*16,true,false,Quality.BALANCED));
  assertEquals(2,interior(40*40,true,false,Quality.BALANCED));
  assertEquals(0,interior(23*23,false,false,Quality.BALANCED));
  assertEquals(0,interior(23*23,true,false,Quality.HIGH));
  assertEquals(1,interior(8*8,true,true,Quality.HIGH));
  assertEquals(2,interior(24*24,true,true,Quality.BALANCED));
 }
 @Test void fiveTiersScreenScaleAndDeadBand(){
  assertEquals(3,exterior(90*90,Quality.BALANCED));
  assertEquals(4,exterior(120*120,Quality.BALANCED));
  assertEquals(3,interior(64*64,true,false,Quality.BALANCED));
  assertEquals(4,interior(96*96,true,false,Quality.BALANCED));
  assertEquals(1600,screenDistance(1600,1080,70),1e-8);
  assertTrue(screenDistance(1600,2160,70)<1600);
  assertTrue(screenDistance(1600,720,90)>1600);
  assertEquals(0,stable(0,1,0,1));
  assertEquals(1,stable(0,1,1,1));
  assertEquals(1,stable(1,0,0,1));
  assertEquals(0,stable(1,0,0,0));
 }
 @Test void visibilityAndMotionKeepOriginalSemantics(){
  assertEquals(0,batchId("outside_foundation"));assertEquals(2,batchId("cover_shell"));
  assertEquals(1,batchId("inside_stators"));assertEquals(4,batchId("rotating_shaft"));
  assertEquals(21,batchId("inside_rotating_blades"));assertEquals(37,batchId("inside_rotating_sweep"));assertEquals(8,batchId("valve_stem"));
  for(int batch:new int[]{0,1,2,4,5,8})for(boolean cut:new boolean[]{false,true})for(boolean maintenance:new boolean[]{false,true}){
   boolean inside=(batch&3)==1,cover=(batch&3)==2;
   assertEquals(!(inside&&!cut||cover&&cut&&!maintenance),visible(batch,cut,maintenance));
  }
 }
 @Test void sweepIsVisualOnlyAndHasHysteresis(){
  assertFalse(swept(false,479,Quality.BALANCED,false));
  assertTrue(swept(false,480,Quality.BALANCED,false));
  assertTrue(swept(true,360,Quality.BALANCED,false));
  assertFalse(swept(true,359,Quality.BALANCED,false));
  assertFalse(swept(true,1500,Quality.HIGH,false));
  assertFalse(swept(true,1500,Quality.FAST,true));
  assertTrue(renderVariant(21,false));assertFalse(renderVariant(21,true));
  assertFalse(renderVariant(37,false));assertTrue(renderVariant(37,true));
  assertTrue(renderVariant(5,true));assertTrue(renderVariant(5,false));
  assertTrue(visible(12,false,false));assertFalse(visible(37,false,false));
 }
 @Test void qualityIsBoundedAndInvalidValuesFallBack(){
  assertEquals(Quality.BALANCED,parse("invalid"));assertEquals(Quality.HIGH,parse("high"));
  for(Quality q:Quality.values())for(boolean all:new boolean[]{false,true})for(boolean compat:new boolean[]{false,true})for(int d=0;d<145;d++){
   int ex=exterior(d*d,q),in=interior(d*d,all,compat,q);
   assertTrue(ex>=0&&ex<=4&&in>=ex&&in<=4);
  }
 }
}
