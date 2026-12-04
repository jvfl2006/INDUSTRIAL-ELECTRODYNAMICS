package io.github.jvfl2006.industrialelectrodynamics;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
/** Explicit branch: never eligible for ordinary ElectricWire series reduction. */
abstract class MonitoredResistance extends AbstractElectricWire {
 private double resistance;
 MonitoredResistance(double r,IElectricNode a,IElectricNode b){super(a,b);resistance=r;}
 public double getResistance(){return resistance;}
 private boolean earthBranch(){return getNode1()==null||getNode2()==null;}
 // Power Grid's incremental conductance update requires two indexed nodes.
 // Ground branches also change the solver's numerical reference selection.
 @Override public void setNetwork(ElectricalNetwork next){
  var previous=getNetwork();super.setNetwork(next);
  if(previous!=next&&earthBranch()){
   if(previous!=null)previous.setDirty();
   if(next!=null)next.setDirty();
  }
 }
 public void setResistance(double r){
  if(!Double.isFinite(r)||r<=0)throw new IllegalArgumentException("resistance");
  if(r==resistance)return;
  double old=conductance();resistance=r;
  if(network!=null){
   if(earthBranch())network.setDirty();
   else network.updateConductance(this,conductance()-old);
  }
 }
 @Override public double conductance(){return 1/resistance;}
}
