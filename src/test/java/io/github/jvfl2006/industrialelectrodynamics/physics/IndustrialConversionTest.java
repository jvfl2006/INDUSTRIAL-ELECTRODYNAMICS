package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class IndustrialConversionTest {
 @Test void voltageIsLineLineForThreePhaseAndBoundedByBus(){assertEquals(13800*Math.sqrt(2.0/3),IndustrialConversion.peak(13800,25000,3),1e-9);assertEquals(2000/Math.sqrt(3),IndustrialConversion.peak(13800,2000,3),1e-9);}
 @Test void energyAndPowerBound(){double peak=1000,dt=.00025,limit=IndustrialConversion.outputLimit(50,.96,dt,peak,3,500,100000);assertTrue(3*peak*limit*dt<=48+1e-9);assertTrue(3*peak*limit<=100000+1e-9);}
}
