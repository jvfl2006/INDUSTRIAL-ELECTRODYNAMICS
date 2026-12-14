package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A trapped exhaust must be vented visibly in time, even with the rotor tripped. */
class LeviathanReliefValveTest {
 private static LeviathanWorldOperation loadedTripped(int steamMb){return loadedTripped(17,steamMb);}
 private static LeviathanWorldOperation loadedTripped(int inletMb,int steamMb){
  var fluids=new LeviathanSteamCircuit.Snapshot(inletMb==0?null:SteamGrade.ULTRA,inletMb,steamMb==0?null:SteamGrade.SPENT,steamMb,9);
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

 @Test void admissionReliefDrainsEightMillionEightHundredFiftyThousandMbWithoutTouchingExhaust(){
  var op=loadedTripped(8_850_000,0);
  assertTrue(op.tripped());
  assertFalse(op.requestVent(),"empty exhaust relief must remain inactive");
  assertTrue(op.requestInletVent(),"inlet relief should work on a stopped or tripped turbine");
  assertFalse(op.requestInletVent(),"duplicate inlet relief requests must not restart the cycle");
  assertEquals(8_850_000,LeviathanStateCodec.read(op.save()).fluids().inletMb(),"opening is not an instant delete");
  assertEquals(LeviathanWorldOperation.VENT_TICKS,op.inletVentTicksRemaining());
  long total=0;
  for(int tick=0;tick<LeviathanWorldOperation.VENT_TICKS;tick++){
   int mb=op.inletVentStep();
   assertTrue(mb>0,"every scheduled purge step should discharge real mass");
   total+=mb;
   var fluids=LeviathanStateCodec.read(op.save()).fluids();
   assertEquals(8_850_000L-total,fluids.inletMb());
   assertEquals(0,fluids.exhaustMb());
   assertEquals(total,op.save().getLong("VentedInletMb"));
  }
  assertEquals(8_850_000L,total);
  assertFalse(op.inletVenting());
  assertEquals(0,op.inletVentStep());
  assertEquals(0,op.inletVentOpening());
  assertEquals(SteamGrade.ULTRA.massUnits(8_850_000),op.save().getLong("VentedInletMassUnits"));
  assertEquals(0,op.save().getLong("VentedExhaustMb"));
  assertTrue(op.canMaintain(),"empty reservoirs should no longer prevent maintenance");
 }
 @Test void inletReliefResumesAfterSaveWithoutDuplicatingOrLosingSteam(){
  var op=loadedTripped(640_000,0);
  assertTrue(op.requestInletVent());
  long first=0;
  for(int tick=0;tick<23;tick++)first+=op.inletVentStep();
  assertTrue(first>0&&first<640_000);
  int remaining=op.inletVentTicksRemaining();
  var saved=op.save();
  var restored=new LeviathanWorldOperation();
  restored.load(saved);
  assertTrue(restored.inletVenting());
  assertEquals(remaining,restored.inletVentTicksRemaining());
  long second=0;int steps=0;
  while(restored.inletVenting()&&steps++<LeviathanWorldOperation.VENT_TICKS)second+=restored.inletVentStep();
  assertFalse(restored.inletVenting());
  assertEquals(640_000L,first+second);
  assertEquals(640_000L,restored.save().getLong("VentedInletMb"));
  assertEquals(0,LeviathanStateCodec.read(restored.save()).fluids().inletMb());
 }
 @Test void inletAndExhaustReliefCanRunIndependently(){
  var op=loadedTripped(2_000,1_200);
  assertTrue(op.requestInletVent());
  assertTrue(op.requestVent());
  int firstInlet=op.inletVentStep();
  int firstExhaust=op.ventStep();
  assertTrue(firstInlet>0&&firstExhaust>0);
  var fluids=LeviathanStateCodec.read(op.save()).fluids();
  assertEquals(2_000-firstInlet,fluids.inletMb());
  assertEquals(1_200-firstExhaust,fluids.exhaustMb());
  while(op.inletVenting())op.inletVentStep();
  assertTrue(op.venting(),"finishing inlet relief must not cancel the independent exhaust valve");
  while(op.venting())op.ventStep();
  assertEquals(0,LeviathanStateCodec.read(op.save()).fluids().inletMb());
  assertEquals(0,LeviathanStateCodec.read(op.save()).fluids().exhaustMb());
  assertEquals(2_000L,op.save().getLong("VentedInletMb"));
  assertEquals(1_200L,op.save().getLong("VentedExhaustMb"));
 }
 @Test void emptyAdmissionCannotOpenInletRelief(){
  var op=loadedTripped(0,600);
  assertFalse(op.requestInletVent());
  assertEquals(0,op.inletVentStep());
  assertTrue(op.requestVent());
 }
}
