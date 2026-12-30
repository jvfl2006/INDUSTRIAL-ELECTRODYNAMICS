package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class HeavySynchronizerTest {
    @Test
    void layoutIsThreeByFourByThreeAndTelemetryRoundTrips() {
        assertEquals(3, CabinetLayout.SYNC.width);
        assertEquals(4, CabinetLayout.SYNC.height);
        assertEquals(3, CabinetLayout.SYNC.depth);
        assertEquals(36, CabinetLayout.SYNC.cells());

        var sync = new EmbeddedSynchronizer(new CompoundTag());
        CompoundTag panel = sync.apiPanel();
        assertEquals("synchronizer", panel.getString("kind"));
        assertTrue(panel.contains("tempC", 99));
        assertTrue(panel.contains("lossW", 99));
        assertTrue(panel.contains("watts", 99));
        assertTrue(panel.contains("ia", 99));
        assertTrue(panel.contains("ib", 99));
        assertTrue(panel.contains("ic", 99));
        assertTrue(panel.contains("loadPct", 99));
        assertTrue(panel.contains("unbalancePct", 99));
        assertTrue(panel.contains("operations", 99));

        CompoundTag snap = sync.snapshot();
        var restored = new EmbeddedSynchronizer(snap);
        assertEquals(panel.getDouble("tempC"), restored.apiPanel().getDouble("tempC"), 1e-6);
        assertEquals(panel.getInt("operations"), restored.apiPanel().getInt("operations"));
    }
}
