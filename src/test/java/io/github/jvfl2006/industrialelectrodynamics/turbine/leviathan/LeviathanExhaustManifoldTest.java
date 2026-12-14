package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Regression for HBM FluidNet's three-adapter/one-reservoir overcount. */
class LeviathanExhaustManifoldTest {
 @Test void threeNozzlesShareOneDrainAuthorityPerServerTick(){
  var op=new LeviathanWorldOperation();
  long a=17L,b=27L,c=37L;
  assertTrue(op.claimExhaustNozzle(1000,a));
  assertTrue(op.claimExhaustNozzle(1000,a));
  assertFalse(op.claimExhaustNozzle(1000,b));
  assertFalse(op.claimExhaustNozzle(1000,c));
  // In the next tick any connected nozzle can win; no physical re-plumbing.
  assertTrue(op.claimExhaustNozzle(1001,c));
  assertFalse(op.claimExhaustNozzle(1001,a));
  assertFalse(op.claimExhaustNozzle(1001,b));
  assertTrue(op.claimExhaustNozzle(1001,c));
  // Old coordinates are not retained across world tick discontinuities.
  assertTrue(op.claimExhaustNozzle(500,b));
  assertFalse(op.claimExhaustNozzle(500,c));
 }
 @Test void deniedAdapterNeverInvokesTheSharedTankProvider(){
  var allowed=new AtomicBoolean(false);
  var sourceCalls=new AtomicInteger();
  var changes=new AtomicInteger();
  var p=new LeviathanGuardedPort(
   ()->{sourceCalls.incrementAndGet();return null;},
   changes::incrementAndGet,()->false,s->{},allowed::get);
  // Pure JVM verifies the *same authority check* called by both Forge
  // drain overloads. A production Forge server test must verify FluidStack
  // integration; bootstrapping Forge in plain JUnit is unsupported.
  assertFalse(p.drainAllowed());
  assertFalse(p.drainAllowed());
  assertEquals(0,sourceCalls.get(),"denied adapters cannot query the reservoir");
  assertEquals(0,changes.get());
  allowed.set(true);
  assertTrue(p.drainAllowed());
  assertEquals(0,sourceCalls.get(),"checking authority is never a fluid operation");
 }

 @Test void authorityClaimIsMetadataOnlyNotAnInventoryMutation(){
  var op=new LeviathanWorldOperation();
  var before=op.save();
  op.claimExhaustNozzle(12,100);
  op.claimExhaustNozzle(12,200);
  var after=op.save();
  assertEquals(before.getCompound("Simulation"),after.getCompound("Simulation"));
  assertEquals(before.getLong("VentedExhaustMb"),after.getLong("VentedExhaustMb"));
 }
}
