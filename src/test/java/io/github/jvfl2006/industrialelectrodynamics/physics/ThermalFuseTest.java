package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ThermalFuseTest {
    @Test void nominalCurrentDoesNotMelt(){
        var s=ThermalFuse.advance(0,false,100,100,100);
        assertFalse(s.blown());assertEquals(1,s.heat(),1e-9);
    }
    @Test void highCurrentMeltsFasterAndLatches(){
        assertFalse(ThermalFuse.advance(0,false,200,100,.1).blown());
        assertTrue(ThermalFuse.advance(0,false,1000,100,.1).blown());
        var s=ThermalFuse.advance(1.44,true,0,100,100);
        assertTrue(s.blown());assertTrue(s.heat()<1e-8);
    }
    @Test void thermalMemoryAndTimeStep(){
        var s=ThermalFuse.advance(0,false,150,100,.4);
        var half=ThermalFuse.advance(0,false,150,100,.2);
        assertEquals(s.heat(),ThermalFuse.advance(half.heat(),false,150,100,.2).heat(),1e-10);
        assertTrue(ThermalFuse.advance(s.heat(),false,0,100,.4).heat()<s.heat());
        assertEquals(s.heat(),ThermalFuse.advance(0,false,-150,100,.4).heat(),1e-10);
    }
}
