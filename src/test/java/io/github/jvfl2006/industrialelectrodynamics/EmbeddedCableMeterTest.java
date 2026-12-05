package io.github.jvfl2006.industrialelectrodynamics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmbeddedCableMeterTest {
    @Test void passiveMeterMatchesDirectCurrentAndDoesNotAdvanceExtraPhysics(){
        try(var g=EmbeddedCableThermalTest.make();var control=EmbeddedCableThermalTest.make()){
            var id=EmbeddedCableThermalTest.id(3);
            g.monitorCable(id);
            assertTrue(g.meterReading(id).isEmpty());
            for(int t=0;t<45;t++){g.tick(t,32,false);control.tick(t,32,false);}
            var m=g.meterReading(id).orElseThrow().values();
            assertTrue(m.rmsAmps()>0);
            assertEquals(Math.abs(m.meanAmps()),m.rmsAmps(),.1);
            assertEquals(m.rmsAmps()*.25,m.rmsVolts(),1e-6);
            assertEquals(m.rmsAmps()*m.rmsAmps()*.25,m.activeWatts(),1e-6);
            assertEquals(control.deviceState(EmbeddedCableThermalTest.id(1)).getCompound("IEDSource").getDouble("DeliveredJ"),
                g.deviceState(EmbeddedCableThermalTest.id(1)).getCompound("IEDSource").getDouble("DeliveredJ"),1e-5);
            g.stopMonitor(id);assertTrue(g.meterReading(id).isEmpty());
        }
    }
}
