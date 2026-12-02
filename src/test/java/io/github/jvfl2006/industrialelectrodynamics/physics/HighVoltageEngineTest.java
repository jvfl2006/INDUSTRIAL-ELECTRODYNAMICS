package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HighVoltageEngineTest {
 @Test void surfaceLedger(){
  var s=new SurfaceEnergy(100);double in=0,loss=0,arc=0;
  for(int i=0;i<1000;i++){double j=i<200?3:0;in+=j;var d=s.deposit(j,.35);loss+=d.dissipated();loss+=s.dissipate(.2,2);arc+=s.withdraw(i%3==0?2:0);
   assertTrue(s.stored()>=0&&s.stored()<=s.capacity());assertEquals(in,s.stored()+loss+arc,1e-8);}
 }
 @Test void splitOrUnloadCannotDuplicateEnergy(){
  var s=new SurfaceEnergy(10);assertEquals(10,s.deposit(100,1).accepted());assertEquals(10,s.withdraw(Double.MAX_VALUE));assertEquals(0,s.withdraw(5));assertEquals(0,s.deposit(Double.NaN,1).accepted());
 }
 @Test void rankingIsFiniteAndReturnAware(){
  assertTrue(DischargeRanking.score(1,1,1)<DischargeRanking.score(1,1,.65));
  assertTrue(DischargeRanking.score(1,1,1)<DischargeRanking.score(1,.55,1));
  assertTrue(Double.isInfinite(DischargeRanking.score(1,0,1)));assertTrue(Double.isInfinite(DischargeRanking.score(Double.NaN,1,1)));
 }
 @Test void insulationUsesSharedBreakdown(){
  for(double v:new double[]{0,50000,100000,200000})for(boolean wet:new boolean[]{false,true}){
   var g=new ArcPhysics.Gap(100,1,wet,false,1);assertEquals(ArcPhysics.canStrike(v,g),GridProtection.flashover(v,100,1,wet));}
 }
}
