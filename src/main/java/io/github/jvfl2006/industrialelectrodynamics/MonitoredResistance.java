package io.github.jvfl2006.industrialelectrodynamics;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
/** Explicit branch: never eligible for ordinary ElectricWire series reduction. */
abstract class MonitoredResistance extends AbstractElectricWire {
 private double resistance;
 MonitoredResistance(double r,IElectricNode a,IElectricNode b){super(a,b);resistance=r;}
 public double getResistance(){return resistance;}
 public void setResistance(double r){if(!Double.isFinite(r)||r<=0)throw new IllegalArgumentException("resistance");double old=conductance();resistance=r;if(network!=null)network.updateConductance(this,conductance()-old);}
 @Override public double conductance(){return 1/resistance;}
}
