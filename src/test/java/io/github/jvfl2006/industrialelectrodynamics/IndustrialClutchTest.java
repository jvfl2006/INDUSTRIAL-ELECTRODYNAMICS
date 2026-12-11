package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialClutch;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class IndustrialClutchTest {
    @Test void distinctRatingsNeverInventTorque(){
        var small=IndustrialClutch.STANDARD;var heavy=IndustrialClutch.HEAVY;
        assertEquals(5000,small.capacity(0,false));assertEquals(500000,heavy.capacity(0,false));
        assertEquals(1671.33,heavy.transmittedLimit(0,false,1671.33));
        assertEquals(0,heavy.transmittedLimit(15,false,500000));assertEquals(0,heavy.capacity(0,true));
        assertEquals(100000,heavy.transmittedLimit(0,false,100000));
    }
    @Test void slipEnergyBalancesExactlyAndDoesNotHeatLockedShaft(){
        double j=306800,dt=.05,torque=500000,source=1680*Math.PI/30;
        var step=RotationalDynamics.step(0,j,torque,dt);
        double slip=IndustrialClutch.slipWork(torque,source,0,step.omega(),dt);
        assertEquals(torque*source*dt,step.workJ()+slip,1e-6);
        assertEquals(0,IndustrialClutch.slipWork(torque,source,source,source,dt),0);
        assertTrue(IndustrialClutch.HEAVY.heat(25,slip)<IndustrialClutch.STANDARD.heat(25,slip));
        assertTrue(IndustrialClutch.HEAVY.cool(200,1)<200);
        assertEquals(slip,IndustrialClutch.slipWork(-torque,-source,0,-step.omega(),dt),1e-6);
    }
}
