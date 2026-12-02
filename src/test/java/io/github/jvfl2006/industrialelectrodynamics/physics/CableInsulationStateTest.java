package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CableInsulationStateTest {
 @Test void failureIsIrreversibleAfterCooling(){
  var p=CableProfile.IED_COPPER_16_INSULATED;
  assertFalse(CableInsulationState.failedAfterHeating(p,false,89.99));
  assertTrue(CableInsulationState.failedAfterHeating(p,false,90));
  assertTrue(CableInsulationState.failedAfterHeating(p,true,20));
  assertTrue(CableInsulationState.failedAfterHeating(p,true,Double.NaN));
 }
 @Test void bareCableDoesNotAcquireInsulationFailure(){
  for(var p:CableProfile.values())if(!p.insulated)assertFalse(CableInsulationState.failedAfterHeating(p,false,500));
 }
 @Test void invalidTemperatureDoesNotDestroyHealthyInsulation(){
  assertFalse(CableInsulationState.failedAfterHeating(CableProfile.IED_COPPER_16_INSULATED,false,Double.NaN));
 }
}
