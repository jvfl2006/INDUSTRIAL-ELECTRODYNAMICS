package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class IcsSignalBusTest {
    private static final IcsSignalBus.Key RPM =
            new IcsSignalBus.Key("minecraft:overworld", 123456L, "rpm");

    @Test void trueReadingsCannotBeReplacedByFictitiousZeros() {
        IcsSignalBus bus = new IcsSignalBus();
        var offline = bus.current(RPM, 10);
        assertEquals(IcsSignalBus.Quality.OFFLINE, offline.quality());
        assertTrue(offline.value().isEmpty());
        assertTrue(bus.publish(RPM, 10, 1500, "rpm"));
        assertEquals(1500, bus.current(RPM, 20).value().orElseThrow());
        assertFalse(bus.publish(RPM, 10, 0, "rpm"), "duplicate tick must not overwrite");
        assertFalse(bus.publish(RPM, 9, 0, "rpm"), "out-of-order sample must not overwrite");
        assertEquals(1500, bus.current(RPM, 20).value().orElseThrow());
        var stale = bus.current(RPM, 51);
        assertEquals(IcsSignalBus.Quality.STALE, stale.quality());
        assertEquals(1500, stale.value().orElseThrow(), "stale values are labelled, not zeroed");
        assertEquals(IcsSignalBus.Quality.STALE, bus.current(RPM, 5).quality(), "clock rewind is stale");
    }

    @Test void channelSweepRequiresObservationFromCurrentTick() {
        IcsSignalBus bus = new IcsSignalBus();
        assertFalse(bus.current(RPM, 10).observedAt(10));
        bus.publish(RPM, 10, 0, "rpm");
        assertTrue(bus.current(RPM, 10).observedAt(10), "a real zero is valid");
        assertFalse(bus.current(RPM, 11).observedAt(11), "cached GOOD is not a fresh observation");
        assertFalse(bus.current(RPM, 51).observedAt(51), "expired observation");
        assertFalse(bus.current(RPM, 9).observedAt(9), "clock rewind");
        bus.publish(RPM, 12, Double.NaN, "rpm");
        assertFalse(bus.current(RPM, 12).observedAt(12));
        bus.publish(RPM, 13, 1500, "rpm");
        assertTrue(bus.current(RPM, 13).observedAt(13), "recovery is immediate");
    }

    @Test void nanAndInfinityRemainInvalidNotPretendZero() {
        IcsSignalBus bus = new IcsSignalBus();
        bus.publish(RPM, 5, Double.NaN, "rpm");
        var reading = bus.current(RPM, 5);
        assertEquals(IcsSignalBus.Quality.INVALID, reading.quality());
        assertTrue(reading.value().isEmpty());
        bus.publish(RPM, 6, Double.POSITIVE_INFINITY, "rpm");
        assertTrue(bus.current(RPM, 6).value().isEmpty());
        bus.publish(RPM, 7, 0, "rpm");
        assertEquals(IcsSignalBus.Quality.GOOD, bus.current(RPM, 7).quality());
        assertEquals(0, bus.current(RPM, 7).value().orElseThrow());
    }

    @Test void signalsHistoriesAndEventsAreMemoryBounded() {
        IcsSignalBus bus = new IcsSignalBus();
        for (int i = 0; i < 500; i++) assertTrue(bus.publish(RPM, i, i, "rpm"));
        List<IcsSignalBus.Reading> hist = bus.history(RPM, 120);
        assertEquals(IcsSignalBus.HISTORY_CAPACITY, hist.size());
        assertEquals(380, hist.get(0).tick());
        assertEquals(499, hist.get(hist.size()-1).tick());
        assertEquals(8, bus.history(RPM, 8).size());
        assertThrows(IllegalArgumentException.class, () -> bus.history(RPM, 121));
        for (int i = 0; i <= IcsSignalBus.MAX_SIGNALS; i++)
            bus.publish(new IcsSignalBus.Key("minecraft:overworld", i, "temp"), i, 20, "K");
        assertEquals(IcsSignalBus.MAX_SIGNALS, bus.size());
        assertTrue(bus.evictions() >= 2);
        assertEquals(IcsSignalBus.Quality.OFFLINE, bus.current(RPM, 700).quality());
    }

    @Test void highAlarmRespectsHysteresisAndAcknowledgement() {
        IcsSignalBus bus = new IcsSignalBus();
        bus.configureAlarm(RPM, IcsSignalBus.Direction.HIGH, 100, 10);
        bus.publish(RPM, 1, 99.9, "rpm");
        assertTrue(bus.recentEvents(10).isEmpty());
        bus.publish(RPM, 2, 100, "rpm");
        assertTrue(bus.alarm(RPM, IcsSignalBus.Direction.HIGH).orElseThrow().active());
        assertEquals(1, bus.recentEvents(10).size());
        assertTrue(bus.acknowledge(RPM, IcsSignalBus.Direction.HIGH));
        assertTrue(bus.alarm(RPM, IcsSignalBus.Direction.HIGH).orElseThrow().acknowledged());
        bus.publish(RPM, 3, 91, "rpm");
        assertEquals(1, bus.recentEvents(10).size(), "don't chatter near threshold");
        bus.publish(RPM, 4, Double.NaN, "rpm");
        assertEquals(1, bus.recentEvents(10).size(), "invalid samples must not clear alarm");
        bus.publish(RPM, 5, 90, "rpm");
        assertFalse(bus.alarm(RPM, IcsSignalBus.Direction.HIGH).orElseThrow().active());
        assertEquals(2, bus.recentEvents(10).size());
        assertFalse(bus.acknowledge(RPM, IcsSignalBus.Direction.HIGH));
    }

    @Test void lowAlarmAndInitialAlarmConfigurationUseActualLatestReading() {
        IcsSignalBus bus = new IcsSignalBus();
        bus.publish(RPM, 1, 8, "rpm");
        bus.configureAlarm(RPM, IcsSignalBus.Direction.LOW, 10, 2);
        assertTrue(bus.alarm(RPM, IcsSignalBus.Direction.LOW).orElseThrow().active());
        bus.publish(RPM, 2, 11.5, "rpm");
        assertTrue(bus.alarm(RPM, IcsSignalBus.Direction.LOW).orElseThrow().active());
        bus.publish(RPM, 3, 12, "rpm");
        assertFalse(bus.alarm(RPM, IcsSignalBus.Direction.LOW).orElseThrow().active());
    }

    @Test void badAddressesAndUnitsAreRejectedBeforeEnteringRegistry() {
        assertThrows(IllegalArgumentException.class, () -> new IcsSignalBus.Key("../world", 0, "rpm"));
        assertThrows(IllegalArgumentException.class, () -> new IcsSignalBus.Key("minecraft:overworld", 0, "make it explode"));
        IcsSignalBus bus = new IcsSignalBus();
        assertThrows(IllegalArgumentException.class, () -> bus.publish(RPM, -1, 1, "rpm"));
        assertThrows(IllegalArgumentException.class, () -> bus.publish(RPM, 1, 1, "a".repeat(25)));
        assertEquals(0, bus.size());
    }
}
