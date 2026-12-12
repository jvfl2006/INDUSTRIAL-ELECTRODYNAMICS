package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LeviathanIntegrationTest {
 private static SteamProfile profile(){
  var map=new EnumMap<SteamGrade,SteamProfile.Stage>(SteamGrade.class);
  for(int i=0;i<4;i++){
   var a=new SteamExpansion.State(1e6/(i+1),600-i*50,3e6-i*1e5,6500+i*100);
   var b=new SteamExpansion.State(1e6/(i+2),550-i*50,2.9e6-i*1e5,6600+i*100);
   map.put(SteamGrade.values()[i],new SteamProfile.Stage(a,b,b.enthalpyJkg()-10000,.8,.9));
  }
  return new SteamProfile("synthetic fixture, not physical calibration",.001,map);
 }
 private static final LeviathanGovernor.Settings OPEN=new LeviathanGovernor.Settings(LeviathanGovernor.Mode.MANUAL,0,1,0,0,20);
 private static final LeviathanSimulation.Limits LIMITS=new LeviathanSimulation.Limits(10000,1500,10);
 @Test void discreteAdmissionAccumulatesAndClearsAcrossGrades(){
  var a=new LeviathanAdmission();int total=0;
  for(int i=0;i<1000;i++)total+=a.allowance(SteamGrade.NORMAL,.5,7);
  assertEquals(3500,total);assertTrue(a.carry()<100);
  a.allowance(SteamGrade.NORMAL,1,33);
  assertEquals(0,a.allowance(SteamGrade.ULTRA,1,0));assertEquals(0,a.carry());
 }
 @Test void steamAndShaftBalanceAcrossBlockedOutletAndTrip(){
  var c=new LeviathanSteamCircuit(100,20);c.fill(SteamGrade.ULTRA,10,false);
  var s=new LeviathanSimulation(c,profile(),LIMITS);
  var first=s.tick(OPEN,1000,10,true);
  assertEquals(8,first.fluids().inletMb());assertEquals(20,first.fluids().exhaustMb());
  assertEquals(6e6,first.energy().accountedJ(),1e-6);
  assertTrue(first.rpm()>0);
  var blocked=s.tick(OPEN,1000,10,true);
  assertEquals(LeviathanSimulation.Status.EXHAUST_BLOCKED,blocked.status());
  assertEquals(8,blocked.fluids().inletMb());assertEquals(6e6,blocked.energy().accountedJ(),1e-6);
  c.drain(SteamGrade.SUPER,20,false);
  var next=s.tick(OPEN,1000,10,true);assertEquals(6,next.fluids().inletMb());
  assertEquals(12e6,next.energy().accountedJ(),1e-6);
  s.trip();var trip=s.tick(OPEN,1000,10,true);
  assertEquals(LeviathanSimulation.Status.TRIPPED,trip.status());assertEquals(0,trip.opening());assertEquals(6,trip.fluids().inletMb());
 }
 @Test void noProfileNoSteamConsumption(){
  var c=new LeviathanSteamCircuit(100,100);c.fill(SteamGrade.ULTRA,10,false);
  var s=new LeviathanSimulation(c,null,LIMITS);
  var r=s.tick(OPEN,1000,10,true);assertEquals(LeviathanSimulation.Status.UNAVAILABLE,r.status());assertEquals(10,r.fluids().inletMb());assertEquals(0,r.energy().accountedJ());
 }
 @Test void restoredSnapshotInvalidatesPreparedPlan(){
  var c=new LeviathanSteamCircuit(100,100);c.fill(SteamGrade.ULTRA,10,false);
  var saved=c.snapshot();var plan=c.prepare(10,profile());assertNotNull(plan);
  c.restore(saved);assertFalse(c.commit(plan));assertTrue(c.commit(c.prepare(10,profile())));
 }
 @Test void blueprintRotationsAndUnavailableChunks(){
  for(int q=0;q<4;q++){
   var map=new HashMap<LeviathanBlueprint.Cell,LeviathanBlueprint.Part>();
   for(var r:LeviathanBlueprint.required(q))assertNull(map.put(r.cell(),r.part()));
   var view=new LeviathanBlueprint.WorldView(){
    public boolean loaded(LeviathanBlueprint.Cell cell){return true;}
    public LeviathanBlueprint.Part part(LeviathanBlueprint.Cell cell){return map.get(cell);}
   };
   assertTrue(LeviathanBlueprint.inspect(q,view).formed());
   map.remove(LeviathanBlueprint.required(q).get(0).cell());
   assertEquals(1,LeviathanBlueprint.inspect(q,view).missing());
  }
  assertFalse(LeviathanBlueprint.inspect(0,new LeviathanBlueprint.WorldView(){
   public boolean loaded(LeviathanBlueprint.Cell cell){return false;}
   public LeviathanBlueprint.Part part(LeviathanBlueprint.Cell cell){throw new AssertionError("unloaded cell inspected");}
  }).formed());
 }
 @Test void telemetryIsBoundedAndDoesNotAdvanceThroughUnloadedTime(){
  var c=new LeviathanSteamCircuit(100,100);
  var sim=new LeviathanSimulation(c,profile(),LIMITS);
  var telemetry=new LeviathanTelemetry(2,1);
  for(int i=0;i<3;i++)telemetry.record(i,sim.tick(OPEN,0,0,true));
  assertEquals(2,telemetry.history().size());
  assertEquals(0,telemetry.phaseTurns());
  assertThrows(IllegalArgumentException.class,()->telemetry.record(2,sim.tick(OPEN,0,0,true)));
 }
}
