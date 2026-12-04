package io.github.jvfl2006.industrialelectrodynamics.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CableVisibilityTest {
    @Test void nearEndOfLongCableIsVisibleEvenWhenMidpointIsFarAway() {
        assertTrue(CableVisibility.withinChunkRange(0,0,120,-1,900,1,8));
    }
    @Test void distantCableIsCulled() {
        assertFalse(CableVisibility.withinChunkRange(0,0,129,-1,900,1,8));
    }
    @Test void negativeCoordinatesAndDiagonalChunkColumns() {
        assertTrue(CableVisibility.withinChunkRange(-235,350,-363,478,-360,480,8));
        assertFalse(CableVisibility.withinChunkRange(-235,350,-364,479,-360,480,8));
    }
    @Test void cameraInsideCableBounds() {
        assertTrue(CableVisibility.withinChunkRange(10,10,0,0,20,20,2));
    }
    @Test void rejectsInvalidGeometry() {
        assertFalse(CableVisibility.withinChunkRange(0,0,Double.NaN,0,20,20,8));
        assertFalse(CableVisibility.withinChunkRange(0,0,20,0,10,20,8));
        assertFalse(CableVisibility.withinChunkRange(0,0,0,0,20,20,0));
    }
}
