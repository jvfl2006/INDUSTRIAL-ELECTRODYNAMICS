package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;

import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Playerless test of the placed divider and its physical terminal wiring. */
final class NativeUhvDividerFixture {
    private final BlockPos source, divider, recorder;
    private final List<BlockPos> placed;
    private final int originalDevices, originalCables;
    private final boolean rated;
    private final double testVolts;
    private int phase;
    private long started;
    private double ratedInput, ratedOutput;

    NativeUhvDividerFixture(ServerLevel level, BlockPos origin, EmbeddedPermanentGrid grid, long tick, boolean rated) {
        this.rated = rated;
        testVolts = rated ? GridKind.UHV_DIVIDER.voltage : 24_000;
        source = origin;
        divider = rated ? origin.south(7) : origin.east(3);
        recorder = rated ? origin.offset(9, 0, 11) : origin.east(6);
        placed = List.of(source, divider, recorder);
        originalDevices = grid.status().devices();
        originalCables = grid.status().cables();
        var instrument = LabRegistry.GRID.get(GridKind.UHV_DIVIDER).get();
        if (rated) {
            require(!level.isRainingAt(origin.above(6)), "wide-span range fixture requires dry game air");
            placeAssembly(level, source, LabRegistry.WIDE_SOURCE.get(), LargeEquipmentLayout.WIDE_SOURCE);
            placeAssembly(level, divider, instrument, LargeEquipmentLayout.UHV_DIVIDER);
        } else {
            put(level, source, LabRegistry.SOURCE.get().defaultBlockState());
            put(level, divider, instrument.defaultBlockState());
        }
        put(level, recorder, LabRegistry.DEVICES.get(LabKind.EXPERIMENTAL_RECORDER).get().defaultBlockState());
        started = tick;
    }

    static void placeAssembly(ServerLevel level, BlockPos pos, Block block, LargeEquipmentLayout layout) {
        var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(LargeEquipmentAssembly.LARGE, true);
        for (int i = 0; i < layout.cells(); i++) {
            var cell = layout.cell(pos, Direction.NORTH, i);
            require(NativeLoadedWorld.loaded(level, cell) && level.isEmptyBlock(cell), "unavailable equipment cell " + cell);
        }
        put(level, pos, state);
        block.setPlacedBy(level, pos, state, null, new ItemStack(block));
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
            sourceView.earthReference(false);
            sourceView.configure(new SourceSettings(true, testVolts, 0, 0, 0, .25, 100));
            phase = 1;
            started = tick;
            return false;
        }
        var observed = grid.livePanel(id(grid, divider));
        require(!grid.suspended(id(grid, divider)), "numerical suspension");
        var meter = grid.livePanel(id(grid, recorder));
        var supply = grid.observeSource(id(grid, source)).snapshot().orElseThrow();
        require(!supply.tripped(), "source protection operated: " + supply + ", last arcs=" + NativeWorldEffects.lastFrame(level).arcs());
        if (phase == 2) {
            if (tick - started < 5) {
                require(!observed.getBoolean("failed"),"brief 2 MV within absolute peak envelope caused premature failure");return false;
            }
            if (!observed.getBoolean("failed")) {
                require(tick - started < 70,"sustained 2 MV did not trigger insulation exposure protection: "+observed);return false;
            }
            // A latch may occur on the last accepted substep of the tick.
            // Verify the open branch on the very next completed authority tick.
            phase = 3;
            started = tick;
            return false;
        }
        if (phase == 3) {
            if (tick == started) return false;
            require(tick == started + 1, "missing first post-trip authority tick");
            var device = id(grid, divider);
            var tap = new EmbeddedPermanentGrid.Terminal(device, 2);
            var common = new EmbeddedPermanentGrid.Terminal(device, 1);
            require(observed.getBoolean("failed") && Math.abs(grid.voltage(tap, common).orElseThrow()) < 1,
                    "overvoltage did not isolate the tap: " + observed);
            remove(level, grid, sourceView);
            LogUtils.getLogger().info("IED_NATIVE_UHV_RATED_DIVIDER_PASS: dry installed input={} V, tap={} V, sustained 2 MV overrange isolated",
                    ratedInput, ratedOutput);
            return true;
        }
        if (tick - started < 10) return false;
        double input = observed.getDouble("primaryV"), output = meter.getDouble("vrms");
        if (!observed.getBoolean("primaryMeasured") || !meter.getBoolean("measured")
                || Math.abs(input - testVolts) >= 1 || Math.abs(output - input / 1000) >= .01) {
            require(tick - started < 100, "incorrect physical tap reading " + supply + " / " + observed + " / " + meter);
            return false;
        }
        require(observed.getBoolean("aux") && observed.getDouble("loss") > 0 && !observed.getBoolean("failed"),
                "tap measurement, loss ledger or protection");
        if (rated) {
            ratedInput = input;
            ratedOutput = output;
            sourceView.configure(new SourceSettings(true, 2_000_000, 0, 0, 0, .25, 100));
            phase = 2;
            started = tick;
            return false;
        }
        remove(level, grid, sourceView);
        LogUtils.getLogger().info("IED_NATIVE_UHV_DIVIDER_PASS: physical input={} V, tap={} V, clean graph removal", input, output);
        return true;
    }

    private void remove(ServerLevel level, EmbeddedPermanentGrid grid, NativeProgrammableSourceEntity sourceView) {
        sourceView.setEnabled(false);
        for (int i = placed.size() - 1; i >= 0; i--) require(level.removeBlock(placed.get(i), false), "cleanup " + placed.get(i));
        require(grid.status().devices() == originalDevices && grid.status().cables() == originalCables, "orphan graph objects");
    }
}
