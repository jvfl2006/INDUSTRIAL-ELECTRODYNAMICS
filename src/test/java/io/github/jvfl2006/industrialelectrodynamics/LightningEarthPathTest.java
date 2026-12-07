package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LightningEarthPathTest {
    private static EmbeddedPermanentGrid.Terminal terminal(){return new EmbeddedPermanentGrid.Terminal(UUID.randomUUID(),0);}
    @Test void rejectsFloatingAndFailedPaths(){
        var a=terminal();var b=terminal();var earth=terminal();
        var broken=new LightningEarthPath(List.of(new LightningEarthPath.Edge(a,b,.01),new LightningEarthPath.Edge(b,earth,1e9)),Map.of(earth,2.0));
        assertTrue(broken.resistance(a).isEmpty());
        var good=new LightningEarthPath(List.of(new LightningEarthPath.Edge(a,b,.01),new LightningEarthPath.Edge(b,earth,.2)),Map.of(earth,2.0));
        assertEquals(2.21,good.resistance(a).orElseThrow(),1e-9);
    }
    @Test void excludesDevicesThatAreNotMetallicBonds(){
        assertFalse(LightningEarthPath.passive(GridKind.ARRESTER));
        assertFalse(LightningEarthPath.passive(GridKind.DISCONNECT));
        assertFalse(LightningEarthPath.passive(GridKind.BREAKER));
        assertFalse(LightningEarthPath.passive(GridKind.PT));
        assertTrue(LightningEarthPath.passive(GridKind.MESH));
        assertTrue(LightningEarthPath.passive(GridKind.WIRE_TERMINAL));
    }
}
