package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeviathanMultiStageTest{
 static SteamProfile profile()throws Exception{
  return SteamProfileReader.read(LeviathanMultiStageTest.class.getResourceAsStream("/assets/industrialelectrodynamics/leviathan/steam-profile.csv"));
 }
 @Test void multistageUsesFinalExhaustEnthalpyAndAllStageWork()throws Exception {
  var p=profile();var c=new LeviathanSteamCircuit(10000,100000);
  c.fill(SteamGrade.ULTRA,100,false);
  var plan=c.prepare(100,p,SteamGrade.SPENT);
  assertNotNull(plan);
  var b=plan.budget();
  double mass=plan.transfer().massUnits()*p.kgPerMassUnit();
  double expectedInput=mass*p.stage(SteamGrade.ULTRA).inlet().enthalpyJkg();
  double expectedExhaust=mass*p.stage(SteamGrade.NORMAL).outlet().enthalpyJkg();
  double totalWork=0;
  for(var grade=SteamGrade.ULTRA;grade!=SteamGrade.SPENT;grade=grade.next()){
   var stage=p.stage(grade);
   totalWork+=SteamExpansion.budget(mass,stage.inlet(),stage.outlet(),
      stage.isentropicOutletH(),stage.efficiency(),stage.mechanicalEfficiency()).shaftAvailableJ();
  }
  assertEquals(expectedInput,b.inputJ(),Math.abs(expectedInput)*1e-10);
  assertEquals(expectedExhaust,b.exhaustJ(),Math.abs(expectedExhaust)*1e-10,
      "The steam leaving the final stage cannot retain the first-stage enthalpy");
  assertEquals(totalWork,b.shaftAvailableJ(),Math.abs(totalWork)*1e-9,
      "All stage work should be available, subject only to the true final drop");
  assertEquals(b.inputJ(),b.exhaustJ()+b.shaftAvailableJ()+b.rejectedJ(),1e-6);
  assertTrue(c.commit(plan));
 }
 @Test void everyRequestedTargetUsesItsOwnOutletEnthalpy()throws Exception {
  var p=profile();
  for(var target:new SteamGrade[]{SteamGrade.SUPER,SteamGrade.DENSE,SteamGrade.NORMAL,SteamGrade.SPENT}){
   var c=new LeviathanSteamCircuit(1000,100_000);
   c.fill(SteamGrade.ULTRA,100,false);
   var plan=c.prepare(100,p,target);
   assertNotNull(plan);
   SteamGrade finalStage=SteamGrade.values()[target.ordinal()-1];
   double mass=plan.transfer().massUnits()*p.kgPerMassUnit();
   assertEquals(mass*p.stage(finalStage).outlet().enthalpyJkg(),plan.budget().exhaustJ(),1e-6);
  }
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
