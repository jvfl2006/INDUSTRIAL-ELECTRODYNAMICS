package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConverterEnergyTest {
    @Test void noFreePowerAndDischarge() {
        assertEquals(0,ConverterEnergy.step(0,10,0,100,.9).deliveredJ(),1e-12);
        var s=ConverterEnergy.step(10,10,0,100,.9);
        assertEquals(9,s.deliveredJ(),1e-12);
        assertEquals(0,s.storedJ(),1e-12);
        assertEquals(1,s.dissipatedJ(),1e-12);
    }
    @Test void boundedStorageAndLosses() {
        var s=ConverterEnergy.step(2,5,10,3,.75);
        assertEquals(5,s.storedJ(),1e-12);
        assertEquals(3,s.deliveredJ(),1e-12);
        assertEquals(4,s.dissipatedJ(),1e-12);
        assertThrows(IllegalArgumentException.class,()->ConverterEnergy.step(0,5,1,1,1.1));
    }
}
