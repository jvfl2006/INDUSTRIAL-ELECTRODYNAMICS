package io.github.jvfl2006.industrialelectrodynamics.ics;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Read-only diagnostics and operator alarm configuration, under admin-only /ied. */
public final class IcsCommands {
    private IcsCommands() {}

    private static void report(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal("IED-ICS | " + message), false);
    }

    private static BlockPos pos(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        // Reject unloaded coordinates rather than force-loading the target machine.
        return BlockPosArgument.getLoadedBlockPos(context, "pos");
    }

    private static IcsSignalBus.Key key(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return IcsServerTelemetry.key(c.getSource().getLevel(), pos(c),
                StringArgumentType.getString(c, "signal"));
    }

    private static String display(IcsSignalBus.Reading reading) {
        String value = reading.value().isPresent()
                ? String.format(Locale.ROOT, "%.3f", reading.value().getAsDouble())
                : "n/a";
        return value + (reading.unit().isBlank() ? "" : " " + reading.unit())
                + " [" + reading.quality() + "; tick " + reading.tick() + "]";
    }

    private static int inspect(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        var level = c.getSource().getLevel();
        BlockPos position = pos(c);
        IcsSignalBus bus = IcsServerTelemetry.bus(level);
        List<IcsSignalBus.Key> keys =
                bus.signalsAt(level.dimension().location().toString(), position.asLong());
        if (keys.isEmpty()) {
            report(c.getSource(), "No published signals at " + position.toShortString()
                    + ". The machine may be unloaded, stopped, or unsupported.");
            return 0;
        }
        report(c.getSource(), keys.size() + " signals at " + position.toShortString());
        for (var key : keys) report(c.getSource(), key.metric() + " = "
                + display(bus.current(key, level.getGameTime())));
        return keys.size();
    }

    private static int history(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        IcsSignalBus bus = IcsServerTelemetry.bus(c.getSource().getLevel());
        var signal = key(c);
        List<IcsSignalBus.Reading> values = bus.history(signal, 12);
        if (values.isEmpty()) {
            report(c.getSource(), "No samples for " + signal.metric());
            return 0;
        }
        report(c.getSource(), signal.metric() + " (last " + values.size() + " samples)");
        for (var value : values) report(c.getSource(), display(value));
        return values.size();
    }

    private static int alarms(CommandContext<CommandSourceStack> c) {
        IcsSignalBus bus = IcsServerTelemetry.bus(c.getSource().getLevel());
        List<IcsSignalBus.AlarmEvent> events = bus.recentEvents(12);
        report(c.getSource(), "Stored signals=" + bus.size() + " evicted=" + bus.evictions()
                + " discardedEvents=" + bus.discardedEvents());
        if (events.isEmpty()) report(c.getSource(), "No alarm transitions recorded.");
        for (var event : events) report(c.getSource(), "tick=" + event.tick()
                + " " + event.signal().dimension()
                + "@" + BlockPos.of(event.signal().position()).toShortString()
                + " " + event.signal().metric() + " " + event.direction()
                + " " + (event.active() ? "ACTIVE" : "CLEARED"));
        return events.size();
    }

    private static int configure(CommandContext<CommandSourceStack> c,
                                 IcsSignalBus.Direction direction) throws CommandSyntaxException {
        var signal = key(c);
        double threshold = DoubleArgumentType.getDouble(c, "threshold");
        double hysteresis = DoubleArgumentType.getDouble(c, "hysteresis");
        IcsServerTelemetry.bus(c.getSource().getLevel())
                .configureAlarm(signal, direction, threshold, hysteresis);
        report(c.getSource(), "Alarm " + direction + " configured on " + signal.metric()
                + ": threshold " + threshold + ", hysteresis " + hysteresis);
        return 1;
    }

    private static int acknowledge(CommandContext<CommandSourceStack> c,
                                   IcsSignalBus.Direction direction) throws CommandSyntaxException {
        boolean accepted = IcsServerTelemetry.bus(c.getSource().getLevel())
                .acknowledge(key(c), direction);
        report(c.getSource(), accepted ? "Alarm acknowledged." : "No active alarm to acknowledge.");
        return accepted ? 1 : 0;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> alarm(
            String literal, IcsSignalBus.Direction direction) {
        return Commands.literal(literal).then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("signal", StringArgumentType.word())
                .then(Commands.argument("threshold", DoubleArgumentType.doubleArg())
                .then(Commands.argument("hysteresis", DoubleArgumentType.doubleArg(0))
                .executes(c -> configure(c, direction))))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> ack(
            String literal, IcsSignalBus.Direction direction) {
        return Commands.literal(literal).then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.argument("signal", StringArgumentType.word())
                .executes(c -> acknowledge(c, direction))));
    }

    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> tree() {
        return Commands.literal("ics")
                .then(Commands.literal("inspect")
                    .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(IcsCommands::inspect)))
                .then(Commands.literal("history")
                    .then(Commands.argument("pos", BlockPosArgument.blockPos())
                    .then(Commands.argument("signal", StringArgumentType.word())
                    .executes(IcsCommands::history))))
                .then(Commands.literal("events").executes(IcsCommands::alarms))
                .then(Commands.literal("alarm").then(alarm("high", IcsSignalBus.Direction.HIGH))
                    .then(alarm("low", IcsSignalBus.Direction.LOW)))
                .then(Commands.literal("ack").then(ack("high", IcsSignalBus.Direction.HIGH))
                    .then(ack("low", IcsSignalBus.Direction.LOW)));
    }
}
