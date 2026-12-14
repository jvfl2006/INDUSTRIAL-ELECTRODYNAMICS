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

    private static int archive(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        var store=IcsHistorianSavedData.open(c.getSource().getLevel());
        var key=key(c);
        if(store.quarantined()){
            report(c.getSource(),"Process historian checkpoint quarantined; original data preserved.");
            return 0;
        }
        var values=store.recent(key,12);
        report(c.getSource(),"Persistent history "+key.metric()+": "+values.size()
                +" readings (one sample per minute, bounded three-hour window)");
        for(var sample:values)report(c.getSource(),"tick "+sample.tick()+" = "
                +String.format(Locale.ROOT,"%.6g",sample.value())+" "+sample.unit());
        return values.size();
    }

    private static int alarms(CommandContext<CommandSourceStack> c) {
        var level=c.getSource().getLevel();
        var journal=IcsAlarmJournal.open(level);
        var bus=IcsServerTelemetry.bus(level);
        if(journal.quarantined()){
            report(c.getSource(),"Persistent alarm journal is quarantined; its original file was preserved.");
            return 0;
        }
        var events=journal.latest(16);
        report(c.getSource(),"Persistent alarm events="+journal.totalEvents()
                +" (retained="+journal.latest(IcsEventLedger.CAPACITY).size()
                +", evicted="+journal.discarded()+"); signals="+bus.size());
        for(var event:events)displayEvent(c.getSource(),event);
        if(events.isEmpty())report(c.getSource(),"No persistent alarm transitions have occurred.");
        return events.size();
    }

    private static void displayEvent(CommandSourceStack source,IcsEventLedger.Event event){
        String measured=event.value().isPresent()
                ?String.format(Locale.ROOT," value=%.5g",event.value().getAsDouble()):"";
        report(source,"#"+event.sequence()+" tick="+event.tick()+" panel="
                +BlockPos.of(event.panelPos()).toShortString()+" target="
                +BlockPos.of(event.targetPos()).toShortString()+" "+event.metric()
                +" "+event.direction()+" "+event.kind()+measured);
    }

    private static int eventsAfter(CommandContext<CommandSourceStack> c) {
        var journal=IcsAlarmJournal.open(c.getSource().getLevel());
        if(journal.quarantined()){
            report(c.getSource(),"Journal quarantined; original data preserved.");
            return 0;
        }
        long cursor=com.mojang.brigadier.arguments.LongArgumentType.getLong(c,"cursor");
        var events=journal.after(cursor,32);
        for(var event:events)displayEvent(c.getSource(),event);
        if(events.isEmpty())report(c.getSource(),"No retained events after #"+cursor);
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
                .then(Commands.literal("archive")
                    .then(Commands.argument("pos", BlockPosArgument.blockPos())
                    .then(Commands.argument("signal", StringArgumentType.word())
                        .executes(IcsCommands::archive))))
                .then(Commands.literal("events").executes(IcsCommands::alarms)
                    .then(Commands.literal("after")
                    .then(Commands.argument("cursor",
                        com.mojang.brigadier.arguments.LongArgumentType.longArg(0))
                        .executes(IcsCommands::eventsAfter))))
                .then(Commands.literal("alarm").then(alarm("high", IcsSignalBus.Direction.HIGH))
                    .then(alarm("low", IcsSignalBus.Direction.LOW)))
                .then(Commands.literal("ack").then(ack("high", IcsSignalBus.Direction.HIGH))
                    .then(ack("low", IcsSignalBus.Direction.LOW)));
    }
}
