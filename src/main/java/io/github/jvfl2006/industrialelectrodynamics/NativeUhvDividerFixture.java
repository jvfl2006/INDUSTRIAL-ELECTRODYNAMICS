package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;

import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Playerless test of the placed divider, physical terminals and rated game range. */
final class NativeUhvDividerFixture {
    private final BlockPos source, divider, recorder;
    private final List<BlockPos> placed;
    private final int originalDevices, originalCables;
    private int phase;
    private long started;

    NativeUhvDividerFixture(ServerLevel level, BlockPos origin, EmbeddedPermanentGrid grid, long tick) {
        source = origin;
        divider = origin.east(3);
        recorder = origin.east(6);
        placed = List.of(source, divider, recorder);
        originalDevices = grid.status().devices();
        originalCables = grid.status().cables();
        put(level, source, LabRegistry.SOURCE.get().defaultBlockState());
        put(level, divider, LabRegistry.GRID.get(GridKind.UHV_DIVIDER).get().defaultBlockState());
        put(level, recorder, LabRegistry.DEVICES.get(LabKind.EXPERIMENTAL_RECORDER).get().defaultBlockState());
        started = tick;
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalStateException("Native voltage divider: " + reason);
    }

    boolean step(ServerLevel level, NativeAuthoritySavedData owner) {
        var grid = owner.grid();
        long tick = owner.totalTicks();
        var sourceView = (NativeProgrammableSourceEntity) level.getBlockEntity(source);
        if (phase == 0) {
            if (placed.stream().anyMatch(pos -> grid.deviceAt(pos.asLong()).isEmpty())) {
                require(tick - started < 60, "device registration timeout");
                return false;
            }
            for (int terminal = 0; terminal < 2; terminal++) wire(level, source, terminal, divider, terminal);
            wire(level, divider, 2, recorder, 0);
            wire(level, divider, 1, recorder, 1);
            sourceView.configure(new SourceSettings(true, GridKind.UHV_DIVIDER.voltage, 0, 0, 0, .25, 100));
            phase = 1;
            started = tick;
            return false;
        }
        var observed = grid.livePanel(id(grid, divider));
        require(!grid.suspended(id(grid, divider)), "numerical suspension");
        if (phase == 1) {
            var meter = grid.livePanel(id(grid, recorder));
            if (!observed.getBoolean("aux") || !observed.getBoolean("primaryMeasured") || !meter.getBoolean("measured")) {
                require(tick - started < 100, "rated samples missing: " + observed);
                return false;
            }
            double input = observed.getDouble("primaryV"), output = meter.getDouble("vrms");
            require(Math.abs(input - GridKind.UHV_DIVIDER.voltage) < 100 && output > 1199 && output <= 1200.05, "incorrect no-load ratio " + input + " / " + output);
            require(observed.getDouble("loss") > 0 && !observed.getBoolean("failed"), "rated heat ledger or protection");
            sourceView.configure(new SourceSettings(true, 2_000_000, 0, 0, 0, .25, 100));
            phase = 2;
            started = tick;
            return false;
        }
        if (tick - started < 5) return false;
        var input = new EmbeddedPermanentGrid.Terminal(id(grid, divider), 2);
        var common = new EmbeddedPermanentGrid.Terminal(id(grid, divider), 1);
        require(observed.getBoolean("failed") && Math.abs(grid.voltage(input, common).orElseThrow()) < 1, "divider did not open after overvoltage");
        sourceView.setEnabled(false);
        for (int i = placed.size() - 1; i >= 0; i--) require(level.removeBlock(placed.get(i), false), "cleanup " + placed.get(i));
        require(grid.status().devices() == originalDevices && grid.status().cables() == originalCables, "orphan graph objects");
        LogUtils.getLogger().info("IED_NATIVE_UHV_DIVIDER_PASS: 1.2 MV virtual input, physical tap measurement, overvoltage isolation and clean graph removal");
        return true;
    }
}
