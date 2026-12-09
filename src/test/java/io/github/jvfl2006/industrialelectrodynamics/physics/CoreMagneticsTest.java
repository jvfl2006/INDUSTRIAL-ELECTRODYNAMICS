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
 @Test void energyDerivative(){var c=CoreMagnetics.forCore(100,20);for(double x:new double[]{.02,.1,.8,-.8})assertEquals(c.current(x),(c.energy(x+1e-6)-c.energy(x-1e-6))/2e-6,1e-4);}
}
