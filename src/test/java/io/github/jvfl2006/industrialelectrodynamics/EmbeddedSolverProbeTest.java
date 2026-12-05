package io.github.jvfl2006.industrialelectrodynamics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmbeddedSolverProbeTest {
    @Test void independentProbeIsRepeatable() {
        var first = EmbeddedSolverProbe.run();
        var second = EmbeddedSolverProbe.run();
        assertTrue(first.passed());
        assertTrue(second.passed());
        assertEquals(first.voltage(), second.voltage(), 1e-7);
        assertEquals(first.current(), second.current(), 1e-7);
    }
}
