package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.CreateStressCalibration;
import io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialClutch;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class IndustrialCreateCalibrationTest {
    @Test void industrialScalePreservesPowerBudgetAndOtherConsumers(){
        double rpm=1680,scale=100,ownImpact=2,capacity=10000000,demand=6560000;
        double free=capacity-demand+ownImpact*rpm;
        double available=CreateStressCalibration.availableTorque(capacity,demand,ownImpact,rpm,scale);
        assertEquals(100*CreateStressCalibration.availableTorque(capacity,demand,ownImpact,rpm),available,1e-8);
        assertEquals(free,CreateStressCalibration.impactForTorque(available,scale)*rpm,1e-8);
        assertEquals(available*rpm*Math.PI/30,free*CreateStressCalibration.wattsPerStressUnit(scale),1e-6);
        assertEquals(0,CreateStressCalibration.availableTorque(100,200,0,rpm,scale));
        assertEquals(0,CreateStressCalibration.availableTorque(capacity,demand,ownImpact,0,scale));
        assertEquals(available,IndustrialClutch.HEAVY.transmittedLimit(0,false,available),1e-8);
        double industrial=CreateStressCalibration.DEFAULT_INDUSTRIAL_SCALE;
        assertEquals(156,industrial);
        double actualAvailable=CreateStressCalibration.availableTorque(capacity,demand,ownImpact,rpm,industrial);
        assertTrue(actualAvailable>500000);
        assertEquals(500000,IndustrialClutch.HEAVY.transmittedLimit(0,false,actualAvailable));
        assertEquals(free,CreateStressCalibration.impactForTorque(actualAvailable,industrial)*rpm,1e-8);
        assertEquals(321699,IndustrialClutch.HEAVY.transmittedLimit(0,false,3216.99*scale),1e-7);
        assertEquals(5000,IndustrialClutch.STANDARD.transmittedLimit(0,false,available));
        assertEquals(1234,CreateStressCalibration.torqueForImpact(CreateStressCalibration.impactForTorque(1234,scale),scale),1e-10);
    }
}
