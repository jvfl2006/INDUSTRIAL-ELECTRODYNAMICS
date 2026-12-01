package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SourceSettingsTest {
    @Test void samplingAndPeak() {
        var s = new SourceSettings(true, 0, 24, 60, 0, 0.01, 100);
        assertFalse(s.adequateStep(0.05));
        assertTrue(s.adequateStep(0.05 / 60));
        assertEquals(24 * Math.sqrt(2), s.emf(Math.PI / 2), 1e-12);
        assertEquals(-24 * Math.sqrt(2), s.emf(-Math.PI / 2), 1e-12);
        assertFalse(s.withEnabled(false).enabled());
    }
    @Test void dcAndBounds() {
        assertTrue(SourceSettings.DEFAULT.adequateStep(0.05));
        assertEquals(24, SourceSettings.DEFAULT.emf(3), 1e-12);
        assertThrows(IllegalArgumentException.class, () -> new SourceSettings(true, 0, 24, 0, 0, 0.01, 100));
        assertThrows(IllegalArgumentException.class, () -> new SourceSettings(true, 24, 0, 0, 0, 0, 100));
    }
}
