package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A tripped turbine must be recoverable without dismantling any structure. */
class LeviathanReliefValveTest {
 @Test void exhaustReliefIsMassConservingAndInvalidatesStalePlans(){
  var c=new LeviathanSteamCircuit(100,1000);
  var initial=new LeviathanSteamCircuit.Snapshot(SteamGrade.ULTRA,10,SteamGrade.SPENT,700,3);
  c.restore(initial);
  long oldRevision=c.snapshot().revision();
  assertEquals(700,c.ventExhaust());
  var after=c.snapshot();
  assertEquals(SteamGrade.ULTRA,after.inletGrade());
  assertEquals(10,after.inletMb());
  assertNull(after.exhaustGrade());
  assertEquals(0,after.exhaustMb());
  assertEquals(oldRevision+1,after.revision());
  assertEquals(0,c.ventExhaust());
  assertEquals(after,c.snapshot(),"second vent must be idempotent");
 }
 @Test void tripDoesNotBlockReliefAndRearmExitsTripGovernorMode(){
  var f=new LeviathanSteamCircuit.Snapshot(SteamGrade.ULTRA,17,SteamGrade.SPENT,1200,9);
  var energy=new LeviathanWorkLedger.Persistent(0,0,0,0,0,0,0);
  var state=new LeviathanSimulation.Persistent(f,energy,new LeviathanGovernor.State(0,0),true);
  var tag=LeviathanStateCodec.write(state);
  tag.putString("Mode","TRIP");
  tag.putString("TargetGrade","SPENT");
  tag.putDouble("TargetRpm",1500);
  tag.putDouble("Manual",.5);
  tag.putDouble("Kp",1);
  tag.putDouble("Ki",.15);
  tag.putDouble("Ramp",.1);
  var op=new LeviathanWorldOperation();
  op.load(tag);
  assertTrue(op.tripped());
  assertEquals(1200,op.ventExhaust());
  assertEquals(1200L,op.save().getLong("VentedExhaustMb"));
  assertEquals(SteamGrade.SPENT.massUnits(1200),op.save().getLong("VentedExhaustMassUnits"));
  assertEquals(17,LeviathanStateCodec.read(op.save()).fluids().inletMb());
  assertEquals(0,LeviathanStateCodec.read(op.save()).fluids().exhaustMb());
  op.resetLocalFault();
  assertFalse(op.tripped());
  assertEquals("STOP",op.save().getString("Mode"),"a reset must not immediately re-trip");
  var restored=new LeviathanWorldOperation();
  restored.load(op.save());
  assertEquals(0,restored.ventExhaust());
  assertEquals(1200L,restored.save().getLong("VentedExhaustMb"));
 }
}
