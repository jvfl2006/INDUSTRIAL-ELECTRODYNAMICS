package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Game loss accounting: conversion and capacity overflow remain internal;
 * envelope damping is split into internal and external loss. The split is a
 * calibration parameter, not a measured real Tesla-coil efficiency. */
public record TeslaLossPartition(double internalJ,double externalJ) {
 public static TeslaLossPartition of(TeslaResonator.Settings s,double stored,double input,double dt,boolean enabled,double totalLoss){
  double accepted=enabled?input*s.efficiency()*TeslaResonator.tuningFactor(s):0;
  double available=Math.min(s.capacityJ(),stored+accepted);
  double damping=available*(-Math.expm1(-dt/s.decaySeconds()));
  double external=Math.min(totalLoss,Math.max(0,damping*.65));
  return new TeslaLossPartition(Math.max(0,totalLoss-external),external);
 }
}
