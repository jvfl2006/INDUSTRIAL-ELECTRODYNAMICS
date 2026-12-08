package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;

import com.mojang.logging.LogUtils;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Two placed three-phase sources feeding the two bridges of a real cabinet. */
final class NativeTwelvePulseFixture {
    private final BlockPos first, second, trigger, rectifier, load;
    private final List<BlockPos> devices;
    private final int originalDevices, originalCables;
    private long started;
    private int phase;

    NativeTwelvePulseFixture(ServerLevel level, BlockPos base, EmbeddedPermanentGrid grid, long tick) {
        first = base;
        trigger = base.north();
        second = base.north(2);
        rectifier = base.offset(4, 0, 1);
        load = base.offset(10, 0, 1);
        devices = List.of(first, second, rectifier, load);
        originalDevices = grid.status().devices();
        originalCables = grid.status().cables();
        var source = LabRegistry.PHASE.get(PhaseKind.SOURCE).get();
        placeCabinet(level, first, Direction.NORTH, source, CabinetLayout.SOURCE);
        placeCabinet(level, second, Direction.SOUTH, source, CabinetLayout.SOURCE);
        var kind = ConverterKind.MV_RECTIFIER_12_3K3;
        placeCabinet(level, rectifier, Direction.NORTH, LabRegistry.CONVERTERS.get(kind).get(), CabinetLayout.of(kind));
        put(level, load, LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState());
        started = tick;
    }

    private static void placeCabinet(ServerLevel level, BlockPos pos, Direction facing, Block block, CabinetLayout layout) {
        var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                .setValue(CabinetAssembly.LARGE, true);
        for (int i = 0; i < layout.cells(); i++) {
            var cell = CabinetAssembly.cell(pos, facing, layout, i);
            require(NativeLoadedWorld.loaded(level, cell) && level.isEmptyBlock(cell), "cabinet footprint " + cell);
        }
        put(level, pos, state);
        block.setPlacedBy(level, pos, state, null, new ItemStack(block));
        require(CabinetAssembly.complete(level, pos, state), "cabinet formation " + pos);
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalStateException("Native twelve-pulse rectifier: " + reason);
    }

    private static void configure(ServerLevel level, BlockPos pos, CompoundTag settings) {
        require(NativeAuthorityRuntime.configureFamily(level, (IedDeviceBlockEntity) level.getBlockEntity(pos), settings),
                "configuration request " + pos);
    }

    private static CompoundTag source(double angle) {
        var settings = new CompoundTag();
        settings.putDouble("volts", 120);
        settings.putDouble("hz", 60);
        settings.putDouble("phase", angle);
        settings.putDouble("resistance", .05);
        settings.putDouble("trip", 100);
        settings.putBoolean("enabled", true);
        settings.putBoolean("redstoneStart", true);
        return settings;
    }

    boolean step(ServerLevel level, NativeAuthoritySavedData owner) {
        var grid = owner.grid();
        long tick = owner.totalTicks();
        if (phase == 0) {
            if (devices.stream().anyMatch(pos -> grid.deviceAt(pos.asLong()).isEmpty())) {
                require(tick - started < 60, "registration timeout");
                return false;
            }
            for (int line = 0; line < 3; line++) {
                wire(level, first, line, rectifier, line);
                wire(level, second, line, rectifier, line + 3);
            }
            for (int pole = 0; pole < 2; pole++) wire(level, rectifier, pole + 6, load, pole);
            require(NativeAuthorityRuntime.configureResistor(level, (IedDeviceBlockEntity) level.getBlockEntity(load), 1000),
                    "load setting");
            var settings = new CompoundTag();
            settings.putDouble("volts", 400);
            settings.putDouble("hz", 60);
            settings.putBoolean("enabled", true);
            configure(level, rectifier, settings);
            configure(level, first, source(0));
            configure(level, second, source(30));
            phase = 1;
            return false;
        }
        if (phase == 1) {
            require(!live(grid, first) && !live(grid, second), "source ran before common trigger");
            put(level, trigger, Blocks.REDSTONE_BLOCK.defaultBlockState());
            started = tick;
            phase = 2;
            return false;
        }
        if (phase == 2) {
            if (tick - started < 35) return false;
            var panel = grid.livePanel(id(grid, rectifier));
            require(!grid.suspended(id(grid, rectifier)) && live(grid, first) && live(grid, second)
                    && panel.getString("faultCode").isEmpty(), "operation " + panel);
            double shift = panel.getDouble("phaseShift");
            require(panel.getBoolean("measured") && panel.contains("phaseShift") && panel.getBoolean("sameSequence")
                    && Math.abs(Math.abs(shift) - 30) < 2 && panel.getDouble("phaseShiftError") < 2, "phase displacement " + panel);
            double input = panel.getDouble("inputJ"), output = panel.getDouble("outputJ"), loss = panel.getDouble("lossJ");
            double consumed = grid.deviceState(id(grid, load)).getCompound("IEDDevice").getDouble("dissipated");
            require(output > 1 && loss > 0 && consumed > 1 && Math.abs(input - output - loss) < .005 * input
                    && consumed <= output * 1.005, "loaded energy ledger " + panel + ", resistor=" + consumed);
            require(level.removeBlock(trigger, false), "redstone trigger removal");
            LogUtils.getLogger().info("Native twelve-pulse measurement: displacement={} degrees, input={} J, output={} J, loss={} J, load={} J",
                    shift, input, output, loss, consumed);
            started = tick;
            phase = 3;
            return false;
        }
        if (tick - started < 3) return false;
        require(!live(grid, first) && !live(grid, second), "both sources must stop when the common signal is removed");
        for (int i = devices.size() - 1; i >= 0; i--) require(level.removeBlock(devices.get(i), false), "cleanup " + devices.get(i));
        require(grid.status().devices() == originalDevices && grid.status().cables() == originalCables, "orphan graph objects");
        LogUtils.getLogger().info("IED_NATIVE_TWELVE_PULSE_PASS: two sources, common redstone start/stop, 12-pulse cabinet, load and cleanup");
        return true;
    }

    private static boolean live(EmbeddedPermanentGrid grid, BlockPos pos) {
        return grid.livePanel(id(grid, pos)).getBoolean("live");
    }
}
