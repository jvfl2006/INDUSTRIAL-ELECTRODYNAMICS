package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IcsAlarmLatchTest {
    private static IcsSignalBus.Reading sample(long tick, double value) {
        return new IcsSignalBus.Reading(tick, OptionalDouble.of(value), "rpm", IcsSignalBus.Quality.GOOD);
    }

    @Test void highThresholdHysteresisAndAcknowledge() {
        IcsAlarmLatch latch = new IcsAlarmLatch(IcsAlarmLatch.Direction.HIGH);
        latch.configure(true, 1500, 50);
        assertEquals(IcsAlarmLatch.Transition.NONE,latch.observe(sample(1,1499),1));
        assertEquals(IcsAlarmLatch.Transition.ACTIVATED,latch.observe(sample(2,1500),2));
        assertTrue(latch.active());
        assertTrue(latch.acknowledge());
        assertFalse(latch.acknowledge());
        assertEquals(IcsAlarmLatch.Transition.NONE,latch.observe(sample(3,1499),3));
        assertTrue(latch.acknowledged());
        assertEquals(IcsAlarmLatch.Transition.CLEARED,latch.observe(sample(4,1450),4));
        assertFalse(latch.acknowledged());
    }

    @Test void poorQualityAndOutOfOrderCannotClearAnAlarm() {
        IcsAlarmLatch latch = new IcsAlarmLatch(IcsAlarmLatch.Direction.LOW);
        latch.configure(true, 30, 5);
        assertEquals(IcsAlarmLatch.Transition.ACTIVATED,latch.observe(sample(1,20),1));
        assertEquals(IcsAlarmLatch.Transition.NONE,latch.observe(
                new IcsSignalBus.Reading(2,OptionalDouble.empty(),"",IcsSignalBus.Quality.OFFLINE),2));
        assertEquals(IcsAlarmLatch.Transition.NONE,latch.observe(sample(2,100),100));
        assertEquals(IcsAlarmLatch.Transition.NONE,latch.observe(sample(1,100),2));
        assertTrue(latch.active());
        assertEquals(IcsAlarmLatch.Transition.CLEARED,latch.observe(sample(110,35),110));
    }

    @Test void restoreSurvivesRestartWithoutFabricatingTransitions() {
        IcsAlarmLatch latch = new IcsAlarmLatch(IcsAlarmLatch.Direction.HIGH);
        latch.restore(true,1200,15,true,true,120);
        assertTrue(latch.acknowledged());
        assertEquals(IcsAlarmLatch.Transition.NONE,latch.observe(sample(120,999),120));
        assertEquals(IcsAlarmLatch.Transition.CLEARED,latch.observe(sample(121,1185),121));
        latch.configure(true,1200,16);
        assertFalse(latch.active());
        assertFalse(latch.acknowledged());
        assertEquals(-1,latch.lastSampleTick());
    }

    @Test void rejectsNonFiniteConfiguration() {
        var latch = new IcsAlarmLatch(IcsAlarmLatch.Direction.HIGH);
        assertThrows(IllegalArgumentException.class,()->latch.configure(true,Double.NaN,1));
        assertThrows(IllegalArgumentException.class,()->latch.configure(true,100,Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class,()->latch.configure(true,100,-1));
        assertThrows(IllegalArgumentException.class,()->latch.restore(true,100,0,true,true,-2));
    }
}
