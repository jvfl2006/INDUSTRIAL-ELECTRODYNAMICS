package io.github.jvfl2006.industrialelectrodynamics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CompactWireConnectorTest {
    @Test void connectorKindsRetainNativeElectricalTopology(){
        assertEquals(2,GridKind.WIRE_TERMINAL.terminals);
        assertEquals(4,GridKind.WIRE_RELAY.terminals);
        assertFalse(GridKind.WIRE_TERMINAL.junction());
        assertTrue(GridKind.WIRE_RELAY.junction());
        assertTrue(GridKind.WIRE_TERMINAL.compactConnector());
        assertTrue(GridKind.WIRE_RELAY.compactConnector());
        assertTrue(GridKind.WIRE_RELAY.exposed());
        assertEquals(GridKind.IED_JUNCTION.resistance,GridKind.WIRE_RELAY.resistance);
        assertEquals(GridKind.IED_TERMINAL.resistance,GridKind.WIRE_TERMINAL.resistance);
    }
}
