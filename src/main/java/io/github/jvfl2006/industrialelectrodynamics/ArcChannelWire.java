package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.ArcPhysics;
import io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
/** Passive dynamic arc. No tick-power extrapolation: solved samples only. */
final class ArcChannelWire extends MonitoredResistance implements IOuterHook {
 private final ArcPhysics.Channel channel=new ArcPhysics.Channel();
 private volatile ArcPhysics.Gap gap;
 private volatile boolean live=true;
 private double pendingJ,pendingReturnJ;private volatile double returnR;private volatile double initialArcR;
 ArcChannelWire(IElectricNode a,IElectricNode b,ArcPhysics.Gap gap){super(GridProtection.OPEN_R,a,b);this.gap=gap;channel.strike();}
 void gap(ArcPhysics.Gap next){gap=next;}
 void initialVoltage(double volts){double hold=io.github.jvfl2006.industrialelectrodynamics.physics.DischargeDynamics.holdingVoltage(gap.length(),gap.wet(),0,false);initialArcR=returnR*hold/Math.max(1,Math.abs(volts)-hold);}
 void returnResistance(double r){returnR=Double.isFinite(r)?Math.max(0,Math.min(GridProtection.OPEN_R/2,r)):0;}
 synchronized double drainReturnJ(){double e=pendingReturnJ;pendingReturnJ=0;return e;}
 boolean live(){return live;}
 synchronized double drainJ(){double e=pendingJ;pendingJ=0;return e;}
 @Override public void preSolve(){double r=Math.min(GridProtection.OPEN_R,Math.max(initialArcR,channel.resistance(gap))+returnR);if(r!=getResistance())setResistance(r);}
 @Override public void postUpperSolve(){
  if(getNetwork()==null||!isConverged())return;
  double i=current(),dt=getNetwork().getDeltaTime(),v=potentialDifference();
  double total=GridProtection.dissipated(v,i,dt);
  double body=Math.min(total,Math.max(0,i*i*returnR*dt));
  double e=channel.sample(v-i*returnR,i,dt,gap);
  synchronized(this){pendingJ=Math.min(1e15,pendingJ+Math.min(e,total-body));pendingReturnJ=Math.min(1e15,pendingReturnJ+body);}
  live=channel.active();initialArcR=0;
 }
}
