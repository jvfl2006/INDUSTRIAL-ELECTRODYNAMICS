package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A trapped exhaust must be vented visibly in time, even with the rotor tripped. */
class LeviathanReliefValveTest {
 private static LeviathanWorldOperation loadedTripped(int steamMb){
  var fluids=new LeviathanSteamCircuit.Snapshot(SteamGrade.ULTRA,17,steamMb==0?null:SteamGrade.SPENT,steamMb,9);
  var ledger=new LeviathanWorkLedger.Persistent(0,0,0,0,0,0,0);
  var state=new LeviathanSimulation.Persistent(fluids,ledger,new LeviathanGovernor.State(0,0),true);
  var t=LeviathanStateCodec.write(state);
  t.putString("Mode","TRIP");t.putString("TargetGrade","SPENT");
  t.putDouble("TargetRpm",1500);t.putDouble("Manual",.5);
  t.putDouble("Kp",1);t.putDouble("Ki",.15);t.putDouble("Ramp",.1);
  var op=new LeviathanWorldOperation();op.load(t);return op;
 }
 @Test void valveDoesNotInstantlyDeleteExhaustAndRequiresEightyObservableTicks(){
  var op=loadedTripped(1200);
  assertTrue(op.tripped());
  assertEquals(1200,LeviathanStateCodec.read(op.save()).fluids().exhaustMb());
  assertTrue(op.requestVent(),"tripped turbine must still allow manual relief");
  assertFalse(op.requestVent(),"cannot begin two overlapping purge cycles");
  assertEquals(1200,LeviathanStateCodec.read(op.save()).fluids().exhaustMb(),
      "valve opening must not teleport steam away");
  assertEquals(LeviathanWorldOperation.VENT_TICKS,op.ventTicksRemaining());
  long total=0;
  for(int tick=0;tick<LeviathanWorldOperation.VENT_TICKS;tick++){
   int drained=op.ventStep();
   assertTrue(drained>0,"the entire relief cycle must have visible mass flow");
   total+=drained;
   assertEquals(total,op.save().getLong("VentedExhaustMb"));
   assertEquals(1200-total,LeviathanStateCodec.read(op.save()).fluids().exhaustMb());
   assertTrue(op.ventTicksRemaining()<=LeviathanWorldOperation.VENT_TICKS-tick-1);
  }
  assertEquals(1200L,total);
  assertFalse(op.venting());
  assertEquals(0,op.ventStep());
  assertEquals(0,op.ventOpening());
  assertEquals(SteamGrade.SPENT.massUnits(1200),op.save().getLong("VentedExhaustMassUnits"));
  assertEquals(17,LeviathanStateCodec.read(op.save()).fluids().inletMb());
  op.resetLocalFault();
  assertFalse(op.tripped());
  assertEquals("STOP",op.save().getString("Mode"),"rearm must not instantly assert TRIP again");
 }
 @Test void savedPartialPurgesResumeWithNoLossOrDuplication(){
  var op=loadedTripped(50000);
  assertTrue(op.requestVent());
  long first=0;
  for(int i=0;i<27;i++)first+=op.ventStep();
  assertTrue(first>0&&first<50000);
  int remaining=op.ventTicksRemaining();
  var restored=new LeviathanWorldOperation();
  restored.load(op.save());
  assertEquals(remaining,restored.ventTicksRemaining());
  long second=0;
  while(restored.venting())second+=restored.ventStep();
  assertEquals(50000L,first+second);
  assertEquals(50000L,restored.save().getLong("VentedExhaustMb"));
  assertEquals(0,LeviathanStateCodec.read(restored.save()).fluids().exhaustMb());
  assertEquals(0,restored.ventStep());
 }
 @Test void emptyExhaustCannotStartDischarge(){
  var op=loadedTripped(0);
  assertFalse(op.requestVent());
  assertEquals(0,op.ventStep());
 }
}
