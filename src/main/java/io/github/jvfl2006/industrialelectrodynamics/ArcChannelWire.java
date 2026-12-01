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
 private double pendingJ;
 ArcChannelWire(IElectricNode a,IElectricNode b,ArcPhysics.Gap gap){super(GridProtection.OPEN_R,a,b);this.gap=gap;channel.strike();}
 void gap(ArcPhysics.Gap next){gap=next;}
 boolean live(){return live;}
 synchronized double drainJ(){double e=pendingJ;pendingJ=0;return e;}
 @Override public void preSolve(){double r=channel.resistance(gap);if(r!=getResistance())setResistance(r);}
 @Override public void postUpperSolve(){
  if(getNetwork()==null||!isConverged())return;
  double e=channel.sample(potentialDifference(),current(),getNetwork().getDeltaTime(),gap);
  synchronized(this){pendingJ=Math.min(1e15,pendingJ+e);}
  live=channel.active();
 }
}
