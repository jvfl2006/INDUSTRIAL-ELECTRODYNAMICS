package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CoreMagneticsTest{
 @Test void thermalMassScalesWithInstalledCoreAndWindingMaterial(){
  assertEquals(2*CoreMagnetics.thermalCapacity(20),CoreMagnetics.thermalCapacity(40),1e-9);
  double base=WindingGeometry.supervisorCopperLength(100,1,new int[0]);
  double larger=WindingGeometry.supervisorCopperLength(300,1,new int[0]);
  assertEquals(3*WindingGeometry.supervisorThermalCapacity(base),WindingGeometry.supervisorThermalCapacity(larger),1e-9);
  assertThrows(IllegalArgumentException.class,()->CoreMagnetics.thermalCapacity(0));
 }
 @Test void kneeContinuousAndPassive(){var c=new CoreMagnetics(2,1,.2);assertEquals(.5,c.current(1),1e-10);assertEquals(-.5,c.current(-1),1e-10);assertEquals(1,c.current(1.1),1e-10);assertEquals(.25,c.energy(1),1e-10);assertEquals(c.energy(-1.1),c.energy(1.1),1e-10);assertTrue(c.energy(1.2)>c.energy(1.1));}
 @Test void reinforcementTracksSeriesReluctanceAndNarrowestSegment(){
  var legacy=CoreMagnetics.forCore(100,20);
  var partial=CoreMagnetics.forCore(100,20,15,1);
  var uniform=CoreMagnetics.forCore(100,20,10,2);
  assertEquals(legacy.knee(),partial.knee());
  assertEquals(legacy.inductance()*4/3,partial.inductance(),1e-12);
  assertEquals(legacy.knee()*2,uniform.knee());
  assertEquals(legacy.inductance()*2,uniform.inductance(),1e-12);
  assertThrows(IllegalArgumentException.class,()->CoreMagnetics.forCore(100,20,15,2));
 }
 @Test void virtualVolumeBeyondFirstLayerChangesMagneticState(){
  var original=CoreMagnetics.forCore(100,20,10,2);
  var thick=CoreMagnetics.forCore(100,20,2.5,8);
  assertEquals(original.inductance()*4,thick.inductance(),1e-10);
  assertEquals(original.knee()*4,thick.knee(),1e-10);
  assertThrows(IllegalArgumentException.class,()->CoreMagnetics.forCore(100,20,1,CoreMagnetics.MAX_LANES+1));
 }
 @Test void metreScaleMatchesEightPixelCoreAndPreservesLegacyModel(){
  var legacy=CoreMagnetics.forCore(1000,20,20,1);
  var metric=CoreMagnetics.forCore(1000,20,20,1,true);
  assertEquals(362.5,metric.knee(),1e-10);
  assertEquals(62.5*legacy.knee(),metric.knee(),1e-10);
  assertEquals(7.5*legacy.inductance(),metric.inductance(),1e-10);
  assertEquals(20*.25*7870*450,CoreMagnetics.thermalCapacity(20,true),1e-7);
  assertEquals(20*.004*.12*7870*450,CoreMagnetics.thermalCapacity(20),1e-7);
  double linkageAt39kV=39000*Math.sqrt(2)/(2*Math.PI*50);
  assertTrue(linkageAt39kV<metric.knee());
  assertTrue(linkageAt39kV>legacy.knee());
  var wider=CoreMagnetics.forCore(1000,20,5,4,true);
  assertEquals(4*metric.knee(),wider.knee(),1e-9);
  assertEquals(4*metric.inductance(),wider.inductance(),1e-9);
  assertEquals(wider,CoreMagnetics.forEquivalentPath(1000,5,4,true));
  assertEquals(2500,WindingGeometry.volumeCopperLength(1000,3,new int[0],new int[0],true),1e-10);
  assertEquals(400,WindingGeometry.volumeCopperLength(1000,3,new int[0],new int[0],false),1e-10);
 }
 @Test void implicitCompanionCrossesEitherKneeWithoutFrozenInductance(){
  var c=new CoreMagnetics(2,1,.2);
  for(double previous:new double[]{-2,-.9,0,.9,2})for(double volts:new double[]{-100,-4,0,4,100})for(double theta:new double[]{.5,1}){
   double dt=.05,r=.01,oldV=3;
   var p=c.companion(previous,oldV,volts,dt,theta,r);
   assertEquals(c.current(p.flux()),p.current(),1e-12);
   assertEquals(previous+dt*((1-theta)*oldV+theta*(volts-r*p.current())),p.flux(),1e-12);
   assertEquals(p.current(),p.conductance()*volts+p.intercept(),1e-11);
  }
  assertEquals(.2,c.companion(.9,0,100,.05,.5,.01).inductance());
  assertEquals(2,c.companion(1.1,0,-10,.05,.5,.01).inductance());
 }
 @Test void energyDerivative(){var c=CoreMagnetics.forCore(100,20);for(double x:new double[]{.02,.1,.8,-.8})assertEquals(c.current(x),(c.energy(x+1e-6)-c.energy(x-1e-6))/2e-6,1e-4);}
}
