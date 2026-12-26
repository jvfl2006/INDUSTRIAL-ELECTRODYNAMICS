package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ThermalWallTest {
    @Test void computesSeamlessMultiBlockLayoutAndExposedEdges() {
        var cells = Set.of(
            new ThermalWall.Cell(0, 0), new ThermalWall.Cell(1, 0), new ThermalWall.Cell(2, 0),
            new ThermalWall.Cell(0, 1), new ThermalWall.Cell(1, 1), new ThermalWall.Cell(2, 1)
        );
        var topLeft = ThermalWall.compute(cells, new ThermalWall.Cell(0, 0));
        assertEquals(3, topLeft.width());
        assertEquals(2, topLeft.height());
        assertEquals(0, topLeft.localU());
        assertEquals(0, topLeft.localV());
        assertFalse(topLeft.left());
        assertTrue(topLeft.right());
        assertFalse(topLeft.up());
        assertTrue(topLeft.down());

        var bottomMid = ThermalWall.compute(cells, new ThermalWall.Cell(1, 1));
        assertEquals(1, bottomMid.localU());
        assertEquals(1, bottomMid.localV());
        assertTrue(bottomMid.left());
        assertTrue(bottomMid.right());
        assertTrue(bottomMid.up());
        assertFalse(bottomMid.down());
    }

    @Test void mapsThermalPercentagesToDistinctVividColors() {
        int empty = ThermalWall.colorFor(-1, 0);
        int cold = ThermalWall.colorFor(0, 0);
        int normal = ThermalWall.colorFor(35, 0);
        int warm = ThermalWall.colorFor(65, 0);
        int hot = ThermalWall.colorFor(85, 0);
        int critA = ThermalWall.colorFor(95, 0);
        int critB = ThermalWall.colorFor(95, 3);

        assertEquals(0x0c1216, empty);
        assertNotEquals(cold, normal);
        assertNotEquals(normal, warm);
        assertNotEquals(warm, hot);
        assertNotEquals(critA, critB);
    }
}
