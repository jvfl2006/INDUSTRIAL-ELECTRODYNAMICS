package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LeviathanReloadGuardTest {
 @Test void incompleteChunkGraphCannotBeTreatedAsReady(){
  assertEquals(LeviathanReloadGuard.Status.WAITING_FOR_CHUNKS,
      LeviathanReloadGuard.inspect(false,0,0,0));
  assertEquals(LeviathanReloadGuard.Status.WAITING_FOR_CHUNKS,
      LeviathanReloadGuard.inspect(false,3,2,200));
 }
 @Test void temporarilyUnresolvedPartEntitiesSuspendOperation(){
  assertEquals(LeviathanReloadGuard.Status.WAITING_FOR_PARTS,
      LeviathanReloadGuard.inspect(true,1,0,0));
  assertEquals(LeviathanReloadGuard.Status.WAITING_FOR_PARTS,
      LeviathanReloadGuard.inspect(true,0,1,0));
 }
 @Test void collisionProxiesMayNotOperateUntilTheirOwnerRestores(){
  assertEquals(LeviathanReloadGuard.Status.WAITING_FOR_PROXIES,
      LeviathanReloadGuard.inspect(true,0,0,1));
 }
 @Test void completeSavedStructureResumesWithoutRedeployment(){
  var loading=LeviathanReloadGuard.inspect(false,0,0,0);
  var rehydrating=LeviathanReloadGuard.inspect(true,1,0,0);
  var recovered=LeviathanReloadGuard.inspect(true,0,0,0);
  assertNotEquals(LeviathanReloadGuard.Status.READY,loading);
  assertNotEquals(LeviathanReloadGuard.Status.READY,rehydrating);
  assertEquals(LeviathanReloadGuard.Status.READY,recovered);
 }
}
