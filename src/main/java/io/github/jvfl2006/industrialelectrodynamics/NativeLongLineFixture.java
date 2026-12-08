package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;

import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.LineParameters;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Real Forge placement and cabling of game pi sections. Electrical lengths
 * belong to the configurable line models; the blocks occupy a compact scene. */
final class NativeLongLineFixture {
    private static final List<Integer> LENGTHS = List.of(2000, 10000, 50000);
    private record Chain(int metres, BlockPos source, List<BlockPos> sections, List<BlockPos> loads, BlockPos meter) {}
    private final List<Chain> chains = new ArrayList<>();
    private final List<BlockPos> placements = new ArrayList<>();
    private final long placedAt;
    private final int originalDevices, originalCables;
    private int wired;
    private long started;
    private boolean energized;

    NativeLongLineFixture(ServerLevel level, BlockPos base, EmbeddedPermanentGrid grid, long tick) {
        placedAt = tick;
        originalDevices = grid.status().devices();
        originalCables = grid.status().cables();
        for (int row = 0; row < LENGTHS.size(); row++) {
            int length = LENGTHS.get(row);
            int count = Math.max(1, length / 5000);
            var source = base.south(row * 8);
            var sections = new ArrayList<BlockPos>();
            var loads = new ArrayList<BlockPos>();
            put(level, source, LabRegistry.PHASE.get(PhaseKind.SOURCE).get().defaultBlockState());
            placements.add(source);
            for (int section = 1; section <= count; section++) {
                var pos = source.east(section * 3);
                put(level, pos, LabRegistry.PHASE.get(PhaseKind.LINE).get().defaultBlockState());
                sections.add(pos);
                placements.add(pos);
            }
            for (int phase = 0; phase < 3; phase++) {
                var load = source.offset((count + 1) * 3, 0, phase * 2);
                put(level, load, LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState());
                loads.add(load);
                placements.add(load);
            }
            var meter = loads.get(0).east(2);
            put(level, meter, LabRegistry.DEVICES.get(LabKind.QUALITY_RECORDER).get().defaultBlockState());
            placements.add(meter);
            chains.add(new Chain(length, source, List.copyOf(sections), List.copyOf(loads), meter));
        }
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalStateException("Native long line: " + reason);
    }

    private static void configure(ServerLevel level, BlockPos pos, CompoundTag settings) {
        require(NativeAuthorityRuntime.configureFamily(level, (IedDeviceBlockEntity) level.getBlockEntity(pos), settings), "configuration " + pos);
    }

    private static CompoundTag source(boolean enabled) {
        var settings = new CompoundTag();
        settings.putBoolean("enabled", enabled);
        settings.putBoolean("redstoneStart", true);
        settings.putDouble("volts", 24);
        settings.putDouble("hz", 60);
        settings.putDouble("resistance", .05);
        settings.putDouble("trip", 100);
        return settings;
    }

    private static void wireChain(ServerLevel level, Chain chain) {
        var parameters = LineParameters.DEFAULT;
        var settings = new CompoundTag();
        settings.putDouble("length", (double) chain.metres() / chain.sections().size());
        settings.putDouble("rp", parameters.resistancePerM());
        settings.putDouble("lp", parameters.inductancePerM());
        settings.putDouble("cp", parameters.capacitancePerM());
        BlockPos previous = chain.source();
        int firstOutput = 0;
        for (var section : chain.sections()) {
            configure(level, section, settings);
            for (int terminal = 0; terminal < 4; terminal++) wire(level, previous, firstOutput + terminal, section, terminal);
            previous = section;
            firstOutput = 4;
        }
        for (int phase = 0; phase < 3; phase++) {
            var load = chain.loads().get(phase);
            require(NativeAuthorityRuntime.configureResistor(level, (IedDeviceBlockEntity) level.getBlockEntity(load), 100), "load setting");
            wire(level, previous, 4 + phase, load, 0);
            wire(level, previous, 7, load, 1);
        }
        for (int terminal = 0; terminal < 2; terminal++) wire(level, chain.loads().get(0), terminal, chain.meter(), terminal);
    }

    boolean step(ServerLevel level, NativeAuthoritySavedData owner) {
        var grid = owner.grid();
        long tick = owner.totalTicks();
        if (wired < chains.size()) {
            if (placements.stream().anyMatch(pos -> grid.deviceAt(pos.asLong()).isEmpty())) {
                require(tick - placedAt < 60, "registered block entity missing");
                return false;
            }
            wireChain(level, chains.get(wired++));
            if (wired == chains.size()) {
                for (var chain : chains) configure(level, chain.source(), source(true));
                started = tick;
            }
            return false;
        }
        if (!energized) {
            for (var chain : chains) {
                require(!grid.livePanel(id(grid, chain.source())).getBoolean("live"), "armed source ran before the redstone signal");
                put(level, chain.source().above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
            energized = true;
            started = tick;
            return false;
        }
        if (tick - started < 80) return false;
        double previousVoltage = Double.POSITIVE_INFINITY;
        var report = new ArrayList<String>();
        for (var chain : chains) {
            var observed = grid.livePanel(id(grid, chain.meter()));
            if (!observed.getBoolean("measured")) {
                require(tick - started < 160, "recorder has no observations at " + chain.metres() + " m: " + observed);
                return false;
            }
            require(!grid.suspended(id(grid, chain.source())), "suspended " + chain.metres() + " m island");
            double voltage = observed.getDouble("vrms");
            require(voltage > 15 && voltage < previousVoltage && voltage < 25, "loaded voltage " + voltage + " at " + chain.metres() + " m");
            previousVoltage = voltage;
            double joules = 0;
            for (var load : chain.loads()) {
                double delivered = grid.deviceState(id(grid, load)).getCompound("IEDDevice").getDouble("dissipated");
                require(Double.isFinite(delivered) && delivered > .1, "load energy absent " + load);
                joules += delivered;
            }
            require(observed.getCompound("qualityHistory").getList("windows", 10).size() > 0, "long line history absent");
            report.add(String.format(java.util.Locale.ROOT, "%d m %.3f V %.3f J", chain.metres(), voltage, joules));
        }
        for (var chain : chains) {
            require(level.removeBlock(chain.source().above(),false),"redstone cleanup");
            configure(level, chain.source(), source(false));
        }
        for (int index = placements.size() - 1; index >= 0; index--) require(level.removeBlock(placements.get(index), false), "cleanup " + placements.get(index));
        require(grid.status().devices() == originalDevices && grid.status().cables() == originalCables, "orphan graph objects");
        LogUtils.getLogger().info("IED_NATIVE_LONG_PI_LINE_PASS: {}", String.join(" / ", report));
        return true;
    }
}
