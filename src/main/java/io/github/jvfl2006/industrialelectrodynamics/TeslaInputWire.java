package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
/** Headless passive MNA input. RF discharge joules are reserved by the
 * controller; future multiblock must consume the returned budget exactly once. */
final class TeslaInputWire extends MonitoredResistance implements IOuterHook {
 private final TeslaController controller;
 private double voltageSquare,commandG=1/GridProtection.OPEN_R,availableDischargeJ;private boolean measured;
 private volatile double demandW;private boolean sampled;
 private volatile TeslaController.State state;
 TeslaInputWire(IElectricNode a,IElectricNode b,TeslaController controller){super(GridProtection.OPEN_R,a,b);this.controller=controller;}
 void demandW(double w){demandW=Double.isFinite(w)?Math.max(0,Math.min(1e8,w)):0;}
 TeslaController.State state(){return state;}
 synchronized boolean takeSampled(){boolean s=sampled;sampled=false;return s;}
 synchronized double drainDischargeJ(){double j=availableDischargeJ;availableDischargeJ=0;return j;}
 @Override public void preSolve(){
  if(getNetwork()==null)return;double dt=getNetwork().getDeltaTime();if(!Double.isFinite(dt)||dt<=0)return;
  double desired=1/controller.resistance(measured?Math.sqrt(voltageSquare):0,demandW);
  // Immediate turn-off, controlled conductance ramp on startup or loading.
  commandG=desired<commandG?desired:commandG+(desired-commandG)*(-Math.expm1(-dt/.05));
  double r=1/commandG;if(r!=getResistance())setResistance(r);
 }
 @Override public void postUpperSolve(){
  if(getNetwork()==null||!isConverged())return;
  double v=potentialDifference(),dt=getNetwork().getDeltaTime();
  state=controller.sample(v,current(),dt,demandW*dt);
  if(Double.isFinite(v)&&Double.isFinite(dt)&&dt>0&&Double.isFinite(v*v)){
   if(!measured&&Math.abs(v)>=1){voltageSquare=v*v;measured=true;}
   else if(measured)voltageSquare+=(v*v-voltageSquare)*(-Math.expm1(-dt/.1));
  }
  synchronized(this){availableDischargeJ+=state.dischargeJ();sampled=true;}
 }
}
