package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;

/** Read-only probe, including coordinates in unloaded chunks. */
final class ElectricalApiCommands {
    private ElectricalApiCommands() {}
    static LiteralArgumentBuilder<CommandSourceStack> tree() {
        return Commands.literal("api")
            .then(ElectricalDiagnosticCommand.tree())
            .then(RuntimeApiCommands.meter()).then(RuntimeApiCommands.events())
            .then(EmbeddedSolverCommands.tree())
            .then(DeviceApiCommands.device()).then(DeviceApiCommands.terminal())
            .then(DeviceApiCommands.cables()).then(DeviceApiCommands.graph())
            .then(Commands.literal("status").executes(c -> {
                c.getSource().sendSuccess(() -> Component.literal("IED Electrical API " +
                    ElectricalReadAccess.REVISION + " | backend: " + ElectricalReadBackend.name(c.getSource().getLevel()) + " | device, graph, instrument and event diagnostics"), false);
                return 1;
            }))
            .then(Commands.literal("source").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .executes(c -> {
                    var level = c.getSource().getLevel();
                    // Unlike getLoadedBlockPos, this only parses the address.
                    var p = BlockPosArgument.getBlockPos(c, "pos");
                    ElectricalReadAccess api = ElectricalReadBackend.open(level);
                    var observation = api.source(new ElectricalReadAccess.Location(
                        level.dimension().location().toString(), p.getX(), p.getY(), p.getZ()));
                    c.getSource().sendSuccess(() -> Component.literal(format(observation)), false);
                    return 1;
                })));
    }
    private static String format(ElectricalReadAccess.SourceObservation observation) {
        var s = observation.snapshot();
        if (s.isEmpty()) return "IED API | " + observation.residency() + " | no live source model available";
        var v = s.get();
        String head = String.format(Locale.ROOT,
            "IED API | %s | %s | enabled=%s tripped=%s\nNominal: DC %.3f V + AC %.3f V RMS @ %.3f Hz | phase %.2f deg | R %.6f ohm | trip %.3f A peak\nSolver dt %.12f s | model samples %d | delivered %.3f J | losses %.3f J",
            observation.residency(), v.operatingState(), v.enabled(), v.tripped(),
            v.dcVolts(), v.acRmsVolts(), v.frequencyHz(), v.phaseDegrees(), v.resistanceOhms(),
            v.peakTripAmps(), v.stepSeconds(), v.solvedSamples(), v.deliveredJoules(), v.internalLossJoules());
        return head + v.measurement().map(m -> String.format(Locale.ROOT,
            "\nLast completed window %.6f s: %.3f V RMS | %.3f A RMS | %.3f W out | %.3f VA | PF %.5f | %.3f J",
            m.seconds(), m.rmsVolts(), m.rmsAmps(), m.activeWatts(), m.apparentVA(), m.powerFactor(), m.energyJoules()))
            .orElse("\nNo completed measurement window (not a zero-voltage reading).");
    }
}
