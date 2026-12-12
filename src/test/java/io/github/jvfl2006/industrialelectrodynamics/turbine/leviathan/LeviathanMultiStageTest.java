package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeviathanMultiStageTest{
 static SteamProfile profile()throws Exception{
  return SteamProfileReader.read(LeviathanMultiStageTest.class.getResourceAsStream("/assets/industrialelectrodynamics/leviathan/steam-profile.csv"));
 }
 @Test void nominalProfileConservesMassAndWorkAcrossAllStages()throws Exception{
  var p=profile();var c=new LeviathanSteamCircuit(100,100);
  c.fill(SteamGrade.ULTRA,20,false);var plan=c.prepare(20,p,SteamGrade.SPENT);
  assertEquals(10,plan.transfer().consumedMb());assertEquals(100,plan.transfer().producedMb());
  assertEquals(SteamGrade.ULTRA.massUnits(10),SteamGrade.SPENT.massUnits(100));
  var b=plan.budget();assertEquals(b.inputJ(),b.exhaustJ()+b.rejectedJ()+b.shaftAvailableJ(),1e-6);
  assertTrue(b.shaftAvailableJ()>0&&b.exhaustJ()>b.shaftAvailableJ());
  assertTrue(c.commit(plan));assertEquals(10,c.snapshot().inletMb());assertNull(c.prepare(20,p,SteamGrade.SPENT));
 }
 @Test void denseToSpentRespectsWholeMassBatches()throws Exception{
  var p=profile();var c=new LeviathanSteamCircuit(100,100);c.fill(SteamGrade.DENSE,19,false);
  var plan=c.prepare(19,p,SteamGrade.SPENT);assertEquals(10,plan.transfer().consumedMb());assertEquals(1,plan.transfer().producedMb());
 }
 @Test void shaftTorqueBoundAtRestCannotCreateFreeSpeed()throws Exception{
  var c=new LeviathanSteamCircuit(100,100);c.fill(SteamGrade.ULTRA,10,false);
  var s=new LeviathanSimulation(c,profile(),new LeviathanSimulation.Limits(10000,1500,10));
  var open=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.MANUAL,0,1,0,0,20);
  var r=s.tick(open,0,0,true,SteamGrade.SPENT,10,100);
  assertTrue(r.rpm()<.01);assertTrue(r.energy().kineticJ()<.01);
  assertEquals(r.energy().accountedJ(),.1*3574613.1372158593,1e-5);
 }
}
