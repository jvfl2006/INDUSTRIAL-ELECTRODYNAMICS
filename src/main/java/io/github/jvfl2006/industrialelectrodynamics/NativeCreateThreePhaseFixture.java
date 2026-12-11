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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Actual Create shaft and a balanced native load, tested separately for star and delta. */
final class NativeCreateThreePhaseFixture {
    private final boolean star;
    private final BlockPos clutch, rotor, pickup, winding, excitation, recorder;
    private final List<BlockPos> loads, devices;
    private final int originalDevices, originalCables;
    private final long placedAt;
    private long energizedAt = -1;
    private long frequencyReadyWindow = -1;

    NativeCreateThreePhaseFixture(ServerLevel level, BlockPos base, EmbeddedPermanentGrid grid, long tick, boolean star) {
        this.star = star;
        clutch = base;
        rotor = base.west();
        pickup = base.west(2);
        winding = rotor.above();
        excitation = base.offset(-1, 2, 3);
        recorder = base.offset(-7, 0, 2);
        loads = List.of(base.offset(-4, 0, 3), base.offset(-4, 0, 5), base.offset(-4, 0, 7));
        devices = List.of(pickup, winding, excitation, recorder, loads.get(0), loads.get(1), loads.get(2));
        originalDevices = grid.status().devices();
        originalCables = grid.status().cables();
        placedAt = tick;
        put(level, clutch, GeneratorRegistry.CLUTCH.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        put(level, rotor, GeneratorRegistry.ROTOR.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        var collector = star ? GeneratorRegistry.AC_STAR.get() : GeneratorRegistry.AC_DELTA.get();
        put(level, pickup, collector.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        put(level, winding, GeneratorRegistry.WINDING.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        put(level, excitation, LabRegistry.SOURCE.get().defaultBlockState());
        put(level, recorder, LabRegistry.DEVICES.get(LabKind.QUALITY_RECORDER).get().defaultBlockState());
        for (var load : loads) put(level, load, LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState());
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalStateException("Create three-phase pickup: " + message);
    }

    boolean step(ServerLevel level, NativeAuthoritySavedData owner) {
        var grid = owner.grid();
        long tick = owner.totalTicks();
        var source = (NativeProgrammableSourceEntity) level.getBlockEntity(excitation);
        if (energizedAt < 0) {
            if (devices.stream().anyMatch(pos -> grid.deviceAt(pos.asLong()).isEmpty())) {
                require(tick - placedAt < 60, "registration timeout");
                return false;
            }
            for (int pole = 0; pole < 2; pole++) wire(level, excitation, pole, winding, pole);
            for (int phase = 0; phase < 3; phase++) {
                var load = loads.get(phase);
                require(NativeAuthorityRuntime.configureResistor(level, (IedDeviceBlockEntity) level.getBlockEntity(load), 100),
                        "load setting " + phase);
                wire(level, pickup, phase, load, 0);
                wire(level, pickup, star ? 3 : (phase + 1) % 3, load, 1);
            }
            wire(level, pickup, 0, recorder, 0);
            wire(level, pickup, 1, recorder, 1);
            source.configure(new SourceSettings(true, 15, 0, 0, 0, .1, 1000));
            energizedAt = tick;
            return false;
        }
        if (tick - energizedAt < 100) return false;
        var generated = grid.livePanel(id(grid, pickup));
        var meter = grid.livePanel(id(grid, recorder));
        var topology = star ? "STAR" : "DELTA";
        require(!grid.suspended(id(grid, pickup)) && generated.getBoolean("active")
                && generated.getString("connection").equals(topology), topology + " operating state " + generated);
        if(!meter.getBoolean("measured")||!generated.contains("measuredHz0")||generated.getDouble("hz")<=1
            ||Math.abs(generated.getDouble("measuredHz0")-generated.getDouble("hz"))>.1*generated.getDouble("hz")){
            frequencyReadyWindow=-1;
            require(tick-energizedAt<1200,topology+" metric rotor startup did not settle: "+generated);
            return false;
        }
        // The quality recorder updates each second, while the collector integrates at least ten cycles.
        // Discard the in-flight startup window and require a complete subsequent window before comparison.
        long windows=generated.getLong("completedCycleWindows");
        if(frequencyReadyWindow<0||windows<frequencyReadyWindow)frequencyReadyWindow=windows;
        if(windows-frequencyReadyWindow<2){
            require(tick-energizedAt<1200,topology+" complete cycle measurement timeout: "+generated);
            return false;
        }
        double frequency = generated.getDouble("measuredHz0"), phaseVolts = generated.getDouble("v0");
        double lineVolts = meter.getDouble("vrms"), ratio = star ? Math.sqrt(3) : 1;
        for(int phase=0;phase<3;phase++){
            double phaseRms=generated.getDouble("v"+phase),lineRms=generated.getDouble("lineRms"+phase);
            require(phaseRms>1&&lineRms>1&&Math.abs(lineRms-phaseRms*ratio)<.05*lineRms,
                topology+" synchronous cycle line/phase relationship "+phase+": "+lineRms+" / "+phaseRms);
        }
        require(Math.abs(lineVolts-generated.getDouble("lineRms0"))<.05*lineVolts,
            topology+" external recorder disagrees with settled line measurement: "+lineVolts+" / "+generated.getDouble("lineRms0"));
        require(frequency > 1 && Math.abs(frequency - generated.getDouble("hz")) <= .1 * frequency
                && phaseVolts > 1 && Math.abs(lineVolts - phaseVolts * ratio) < .05 * lineVolts,
                topology + " line/phase relationship " + lineVolts + " / " + phaseVolts + " at " + frequency + " Hz");
        double loadEnergy = 0;
        for (var load : loads) {
            double joules = grid.deviceState(id(grid, load)).getCompound("IEDDevice").getDouble("dissipated");
            require(joules > .01, topology + " unpowered phase " + load);
            loadEnergy += joules;
        }
        double shaft = generated.getDouble("mechanicalJ"), output = generated.getDouble("electricalJ");
        double loss = generated.getDouble("lossJ"), unresolved = generated.getDouble("unresolvedJ");
        require(shaft > 0 && output > 0 && loss > 0 && unresolved >= 0 && unresolved < .005 * shaft
                && Math.abs(shaft - output - loss - unresolved - generated.getDouble("armatureStoredJ") - generated.getDouble("armatureDampingJ") + generated.getDouble("armatureStructureJ")) <= .005 * shaft && loadEnergy <= output * 1.005,
                topology + " energy ledger " + generated + ", load=" + loadEnergy);
        source.setEnabled(false);
        for (int i = devices.size() - 1; i >= 0; i--) require(level.removeBlock(devices.get(i), false), "cleanup " + devices.get(i));
        require(level.removeBlock(rotor, false) && level.removeBlock(clutch, false), "shaft cleanup");
        require(grid.status().devices() == originalDevices && grid.status().cables() == originalCables, "orphan graph objects");
        LogUtils.getLogger().info("IED_NATIVE_CREATE_THREE_PHASE_PASS: {} line={} V armature={} V frequency={} Hz shaft={} J output={} J loss={} J load={} J",
                topology, lineVolts, phaseVolts, frequency, shaft, output, loss, loadEnergy);
        return true;
    }
}
