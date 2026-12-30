package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class HeavySynchronizerTest {
    @Test
    void layoutIsFiveByFourByThreeAndTelemetryRoundTrips() {
        assertEquals(5, CabinetLayout.SYNC.width);
        assertEquals(4, CabinetLayout.SYNC.height);
        assertEquals(3, CabinetLayout.SYNC.depth);
        assertEquals(60, CabinetLayout.SYNC.cells());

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

        for (var facing : new net.minecraft.core.Direction[]{
                net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST,
                net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST}) {
            for (int i = 0; i < 6; i++) {
                int cellIdx = CabinetGeometry.syncBushingCellIndex(i);
                var cell = CabinetAssembly.cell(net.minecraft.core.BlockPos.ZERO, facing, CabinetLayout.SYNC, cellIdx);
                var local = CabinetGeometry.syncBushingLocalTerminal(i, facing);
                var canonical = CabinetGeometry.syncBushingCanonicalTerminal(i, facing);
                var point = local.getOrigin().add(cell.getX(), cell.getY(), cell.getZ());
                assertTrue(point.distanceToSqr(canonical.getOrigin()) < 1e-12, "Mismatch at " + facing + " #" + i);
            }
        }
    }
}
