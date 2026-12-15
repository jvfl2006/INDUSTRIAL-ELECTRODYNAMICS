package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

/**
 * Passive restoration gate for the Leviathan multiblock. A loading-time
 * inconsistency may stop operation, but must never trigger block deletion.
 *
 * Actual block destruction is handled by explicit onRemove/onBroken paths,
 * rather than by this read-only readiness check.
 */
public final class LeviathanReloadGuard {
 private LeviathanReloadGuard(){}
 public enum Status {READY, WAITING_FOR_CHUNKS, WAITING_FOR_PARTS, WAITING_FOR_PROXIES}

 /** Inputs are observations, not permission to dismantle anything. */
 public static Status inspect(boolean footprintLoaded,int missing,int wrong,int invalidProxies){
  if(!footprintLoaded)return Status.WAITING_FOR_CHUNKS;
  if(missing>0||wrong>0)return Status.WAITING_FOR_PARTS;
  if(invalidProxies>0)return Status.WAITING_FOR_PROXIES;
  return Status.READY;
 }
}
