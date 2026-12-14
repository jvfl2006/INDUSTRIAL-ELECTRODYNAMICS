package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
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
 @Test void deniedDrainNeverTouchesTheSharedTankEvenOnSimulation(){
  // Forge FluidStack.EMPTY accesses vanilla registries; bootstrap the pure JUnit VM.
  net.minecraft.SharedConstants.tryDetectVersion();
  net.minecraft.server.Bootstrap.bootStrap();
  var allowed=new AtomicBoolean(false);
  var sourceCalls=new AtomicInteger();
  var changes=new AtomicInteger();
  var p=new LeviathanGuardedPort(
   ()->{sourceCalls.incrementAndGet();return null;},
   changes::incrementAndGet,()->false,s->{},allowed::get);
  assertTrue(p.drain(1_000,IFluidHandler.FluidAction.SIMULATE).isEmpty());
  assertTrue(p.drain(1_000,IFluidHandler.FluidAction.EXECUTE).isEmpty());
  assertEquals(0,sourceCalls.get(),"a denied adapter must never advertise the reservoir");
  assertEquals(0,changes.get());
  allowed.set(true);
  assertTrue(p.drain(1_000,IFluidHandler.FluidAction.SIMULATE).isEmpty());
  assertEquals(1,sourceCalls.get(),"the authorized adapter reaches the actual handler");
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
