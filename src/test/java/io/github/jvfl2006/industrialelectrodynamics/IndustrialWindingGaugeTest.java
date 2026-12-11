package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingGeometry;
class IndustrialWindingGaugeTest{
 @Test void volumeAndResistanceScaleWithCopperArea(){
  double length=4330;assertEquals(12.4126667,WindingGeometry.supervisorResistance(length,6),1e-5);
  assertEquals(WindingGeometry.supervisorResistance(length,6)/10,WindingGeometry.supervisorResistance(length,60),1e-9);
  assertEquals(10*WindingGeometry.supervisorThermalCapacity(length,6),WindingGeometry.supervisorThermalCapacity(length,60),1e-6);
  assertTrue(WindingGeometry.maxCopperAreaMm2(length,15,true)>600);
  assertThrows(IllegalArgumentException.class,()->WindingGeometry.windingAreaMm2(1000,length,15,true));
  assertThrows(IllegalArgumentException.class,()->WindingGeometry.windingAreaMm2(16,length,15,false));
 }
}
