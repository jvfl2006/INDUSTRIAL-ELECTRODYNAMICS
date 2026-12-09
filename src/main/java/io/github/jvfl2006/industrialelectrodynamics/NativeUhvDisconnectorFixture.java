package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;

import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Real footprint, terminal aliases, blade travel, energized load, and teardown. */
final class NativeUhvDisconnectorFixture {
    private static final GridKind KIND = GridKind.DISCONNECT_UHV;
    private static final Direction FACING = Direction.NORTH;
    private final BlockPos master, source, load;
    private final LargeEquipmentLayout layout = LargeEquipmentLayout.of(KIND);
    private final int initialDevices, initialCables;
    private int phase;
    private long started;
    private double openGap;

    NativeUhvDisconnectorFixture(ServerLevel level, BlockPos base, EmbeddedPermanentGrid grid, long tick) {
        master = base;
        source = base.offset(-3, 3, -2);
        load = base.offset(layout.width + 2, 3, -2);
        initialDevices = grid.status().devices();
        initialCables = grid.status().cables();
        var block = LabRegistry.GRID.get(KIND).get();
        var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, FACING)
                .setValue(LargeEquipmentAssembly.LARGE, true);
        for (int i = 0; i < layout.cells(); i++) {
            var cell = layout.cell(master, FACING, i);
            require(NativeLoadedWorld.loaded(level, cell) && level.isEmptyBlock(cell), "unavailable cell " + cell);
        }
        put(level, master, state);
        block.setPlacedBy(level, master, state, null, new ItemStack(block));
        put(level, source, LabRegistry.SOURCE.get().defaultBlockState());
        put(level, load, LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState());
        started = tick;
    }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException("Native UHV disconnector: " + reason);
    }

    boolean step(ServerLevel level, NativeAuthoritySavedData owner) {
        var grid = owner.grid();
        long tick = owner.totalTicks();
        if (phase == 0) {
            if (List.of(source, master, load).stream().anyMatch(pos -> grid.deviceAt(pos.asLong()).isEmpty())) {
                require(tick - started < 60, "registration timeout");
                return false;
            }
            var footprint = PersistentGridFootprint.read(grid.deviceState(id(grid, master)));
            require(footprint.verify(level) == PersistentGridFootprint.Status.COMPLETE, "incomplete footprint");
            var leftCell = layout.cell(master, FACING, layout.portCell(0));
            var rightCell = layout.cell(master, FACING, layout.portCell(1));
            wire(level, source, 0, leftCell, 0);
            wire(level, rightCell, 1, load, 0);
            wire(level, source, 1, load, 1);
            require(NativeAuthorityRuntime.configureResistor(level, (IedDeviceBlockEntity) level.getBlockEntity(load), 1000),
                    "load setting");
            ((NativeProgrammableSourceEntity) level.getBlockEntity(source)).configure(new SourceSettings(true, 24, 0, 0, 0, .25, 100));
            phase = 1;
            return false;
        }
        var switchView = (NativeGridEntity) level.getBlockEntity(master);
        var switchId = id(grid, master);
        var panel = grid.livePanel(switchId);
        require(!grid.suspended(switchId) && !panel.getBoolean("failed") && !panel.getBoolean("tripped"), "status " + panel);
        var loadId = id(grid, load);
        double volts = grid.voltage(new EmbeddedPermanentGrid.Terminal(loadId, 0),
                new EmbeddedPermanentGrid.Terminal(loadId, 1)).orElseThrow();
        if (phase == 1) {
            require(!panel.getBoolean("closed") && Math.abs(volts) < .01, "initial isolation " + volts);
            openGap = panel.getDouble("gap");
            require(openGap == AirSwitchGeometry.of(layout).gap(0), "modeled air gap " + openGap);
            switchView.toggle();
            started = tick;
            phase = 2;
            return false;
        }
        if (phase == 2) {
            // Blade travel advances after the solve. The last travel tick
            // can display closed before the next electrical step sees contact.
            if (!panel.getBoolean("closed") || volts <= 23.9) {
                require(tick - started < 80, "blades did not deliver voltage when closed: " + panel + ", load=" + volts);
                return false;
            }
            require(panel.getInt("motion") == MotionProfile.STEPS && panel.getDouble("gap") < openGap,
                    "closed blade geometry " + panel);
            switchView.toggle();
            started = tick;
            phase = 3;
            return false;
        }
        if (phase == 3 || phase == 6) {
            if (panel.getInt("motion") != 0) {
                require(tick - started < 80, "blades did not reopen");
                return false;
            }
            require(!panel.getBoolean("closed") && panel.getDouble("gap") == openGap && Math.abs(volts) < .01,
                    "isolation after reopening " + volts);
            // Repeat the same ordinary-voltage gameplay cycle in rain.
            // Do not alter protection settings or claim a rated weather test.
            if (phase == 3) {
                level.setWeatherParameters(0, 6000, true, false);
                phase = 4;
            } else {
                require(level.isRainingAt(master.above(12)), "rain ended before reopening");
                level.setWeatherParameters(6000, 0, false, false);
                phase = 7;
            }
            started = tick;
            return false;
        }
        if (phase == 4) {
            if (!level.isRainingAt(master.above(12))) {
                require(tick - started < 140, "rain did not reach the disposable game fixture");
                return false;
            }
            require(!panel.getBoolean("closed") && Math.abs(volts) < .01, "wet open-state isolation");
            switchView.toggle();
            started = tick;
            phase = 5;
            return false;
        }
        if (phase == 5) {
            require(level.isRainingAt(master.above(12)), "rain ended during closure");
            if (!panel.getBoolean("closed") || volts <= 23.9) {
                require(tick - started < 80, "wet closure did not deliver ordinary load voltage");
                return false;
            }
            require(panel.getInt("motion") == MotionProfile.STEPS, "wet travel completion");
            switchView.toggle();
            started = tick;
            phase = 6;
            return false;
        }
        require(phase == 7, "unexpected test phase " + phase);
        if (level.isRaining()) {
            require(tick - started < 140, "clear weather was not restored");
            return false;
        }
        require(!panel.getBoolean("closed") && Math.abs(volts) < .01, "isolation after weather restored");
        ((NativeProgrammableSourceEntity) level.getBlockEntity(source)).setEnabled(false);
        require(level.removeBlock(master, false), "master removal");
        for (int i = 1; i < layout.cells(); i++) {
            require(level.isEmptyBlock(layout.cell(master, FACING, i)), "orphan physical section " + i);
        }
        require(level.removeBlock(source, false) && level.removeBlock(load, false), "test circuit removal");
        require(grid.status().devices() == initialDevices && grid.status().cables() == initialCables, "orphan graph objects");
        LogUtils.getLogger().info("IED_NATIVE_UHV_DISCONNECTOR_PASS: 300 cells, physical terminal aliases, open gap={} m, ordinary load switched in dry and rainy game weather, removed",
                openGap);
        return true;
    }
}
