package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;

import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Disposable AC fixture using the live Create shaft and IED's native electrical graph. */
final class NativeCreateAcChainFixture {
    private final BlockPos clutch, rotor, collector, winding, exciter, stepUp, stepDown, load, recorder;
    private final List<BlockPos> devices;
    private final int priorDevices, priorCables;
    private final long placedAt;
    private long energizedAt = -1;
    private long measuredAt = -1;
    private double startupUnresolved;

    NativeCreateAcChainFixture(ServerLevel level, BlockPos base, EmbeddedPermanentGrid grid, long tick) {
        clutch = base;
        rotor = base.west();
        collector = base.west(2);
        winding = rotor.above();
        exciter = base.offset(-1, 2, 3);
        stepUp = base.offset(-4, 0, 2);
        stepDown = base.offset(-7, 0, 9);
        load = base.offset(-4, 0, 9);
        recorder = base.offset(-2, 0, 9);
        devices = List.of(collector, winding, exciter, stepUp, stepDown, load, recorder);
        priorDevices = grid.status().devices();
        priorCables = grid.status().cables();
        placedAt = tick;
        put(level, clutch, GeneratorRegistry.CLUTCH.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        put(level, rotor, GeneratorRegistry.ROTOR.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        put(level, collector, GeneratorRegistry.AC_SINGLE.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        put(level, winding, GeneratorRegistry.WINDING.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        put(level, exciter, LabRegistry.SOURCE.get().defaultBlockState());
        put(level, stepUp, LabRegistry.TRANSFORMER.get().defaultBlockState());
        put(level, stepDown, LabRegistry.TRANSFORMER.get().defaultBlockState());
        put(level, load, LabRegistry.DEVICES.get(LabKind.RESISTOR_INDUSTRIAL).get().defaultBlockState());
        put(level, recorder, LabRegistry.DEVICES.get(LabKind.QUALITY_RECORDER).get().defaultBlockState());
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalStateException("Create alternating-current chain: " + reason);
    }

    private static void turns(ServerLevel level, BlockPos pos, int primary, int secondary) {
        var config = new CompoundTag();
        config.putDouble("p", primary);
        config.putDouble("s", secondary);
        require(NativeAuthorityRuntime.configureFamily(level, (IedDeviceBlockEntity) level.getBlockEntity(pos), config), "turns command " + pos);
    }

    boolean step(ServerLevel level, NativeAuthoritySavedData owner) {
        var grid = owner.grid();
        long tick = owner.totalTicks();
        var source = (NativeProgrammableSourceEntity) level.getBlockEntity(exciter);
        if (energizedAt < 0) {
            if (devices.stream().anyMatch(pos -> grid.deviceAt(pos.asLong()).isEmpty())) {
                require(tick - placedAt < 60, "device registration timeout");
                return false;
            }
            turns(level, stepUp, 400, 800);
            turns(level, stepDown, 800, 400);
            require(NativeAuthorityRuntime.configureResistor(level, (IedDeviceBlockEntity) level.getBlockEntity(load), 100), "industrial load setting");
            for (int pole = 0; pole < 2; pole++) {
                wire(level, exciter, pole, winding, pole);
                wire(level, collector, pole, stepUp, pole);
                wire(level, stepUp, pole + 2, stepDown, pole);
                wire(level, stepDown, pole + 2, load, pole);
                wire(level, load, pole, recorder, pole);
            }
            source.configure(new SourceSettings(true, 15, 0, 0, 0, .1, 1000));
            energizedAt = tick;
            return false;
        }
        var generated = grid.livePanel(id(grid, collector));
        var up = grid.livePanel(id(grid, stepUp));
        var down = grid.livePanel(id(grid, stepDown));
        var meter = grid.livePanel(id(grid, recorder));
        double delivered = grid.deviceState(id(grid, load)).getCompound("IEDDevice").getDouble("dissipated");
        if (tick - energizedAt < 80) return false;
        boolean measured = generated.getBoolean("active") && generated.contains("measuredHz0")
            && up.getBoolean("smeasured") && up.getBoolean("pmeasured")
            && down.getBoolean("smeasured") && down.getBoolean("pmeasured")
            && meter.getBoolean("measured") && delivered > .01;
        if (!measured) {
            require(tick - energizedAt < 240, "load energy=" + delivered + " generator=" + generated + " step-up=" + up + " step-down=" + down);
            return false;
        }
        double unresolved = generated.getDouble("unresolvedJ");
        if (measuredAt < 0) {
            measuredAt = tick;
            startupUnresolved = unresolved;
        }
        require(!grid.suspended(id(grid,collector)) && unresolved == startupUnresolved,
            "unresolved shaft energy changed during steady measurement: " + startupUnresolved + " -> " + unresolved + " / " + generated);
        if (tick - measuredAt < 20) return false;
        double mechanical = generated.getDouble("mechanicalJ");
        double electrical = generated.getDouble("electricalJ");
        double losses = generated.getDouble("lossJ");
        double tolerance = .005 * mechanical;
        require(mechanical > 0 && electrical > 0 && losses >= 0 && unresolved >= 0, "invalid generator work ledger: " + generated);
        require(Math.abs(mechanical - electrical - losses - unresolved) <= tolerance, "generator energy residual: " + generated);
        require(delivered <= electrical + tolerance, "load energy exceeds generated electrical energy");
        double measuredFrequency = generated.getDouble("measuredHz0");
        require(measuredFrequency > 1 && Math.abs(measuredFrequency - generated.getDouble("hz")) <= generated.getDouble("hz") * .1, "AC frequency does not follow actual shaft speed");
        require(up.getDouble("sv") > up.getDouble("pv") && down.getDouble("pv") > down.getDouble("sv"), "measured transformation directions");
        require(meter.getCompound("qualityHistory").getList("windows", 10).size() > 0, "load history missing");
        source.setEnabled(false);
        for (int i = devices.size() - 1; i >= 0; i--) require(level.removeBlock(devices.get(i), false), "cleanup " + devices.get(i));
        require(level.removeBlock(rotor, false) && level.removeBlock(clutch, false), "shaft cleanup");
        require(grid.status().devices() == priorDevices && grid.status().cables() == priorCables, "orphan graph objects");
        LogUtils.getLogger().info("IED_NATIVE_CREATE_AC_CHAIN_PASS: frequency={} Hz step-up={} -> {} V step-down={} -> {} V shaft={} J generated={} J armature-loss={} J startup-unresolved={} J load={} J",
            measuredFrequency, up.getDouble("pv"), up.getDouble("sv"), down.getDouble("pv"), down.getDouble("sv"), mechanical, electrical, losses, unresolved, delivered);
        return true;
    }
}
