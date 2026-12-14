package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class LabCommands {
    private static final SimpleCommandExceptionType NOT_SOURCE = new SimpleCommandExceptionType(Component.literal("Not an IED programmable source at that position."));
    private static final SimpleCommandExceptionType NOT_CREATIVE = new SimpleCommandExceptionType(Component.literal("Use creative mode to configure experimental sources."));
    private static double d(CommandContext<CommandSourceStack> c, String name) { return DoubleArgumentType.getDouble(c, name); }
    private static IedSourceControl source(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        var pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        if (c.getSource().getLevel().getBlockEntity(pos) instanceof IedSourceControl s) return s;
        throw NOT_SOURCE.create();
    }
    private static void creative(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        if (c.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player p && !p.isCreative())
            throw NOT_CREATIVE.create();
    }
    private static int configure(CommandContext<CommandSourceStack> c, SourceSettings settings) throws CommandSyntaxException {
        creative(c); var s = source(c); s.configure(settings);
        c.getSource().sendSuccess(s::report, false); return 1;
    }
    private static int toggle(CommandContext<CommandSourceStack> c, boolean on) throws CommandSyntaxException {
        creative(c); var s = source(c); s.setEnabled(on);
        c.getSource().sendSuccess(s::report, false); return 1;
    }
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ied")
            .requires(s -> s.hasPermission(2))
            .then(ElectricalApiCommands.tree())
            .then(ElectricalDiagnosticCommand.tree())
            .then(IedRorAdminCommands.tree())
            .then(io.github.jvfl2006.industrialelectrodynamics.ics.IcsCommands.tree())
            .then(io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanAdminCommand.tree())
            .then(Commands.literal("cables").executes(c->{
                for(String line:ElectricalReadBackend.cables(c.getSource().getLevel(),c.getSource().getPosition()))
                    c.getSource().sendSuccess(()->Component.literal(line),false);
                return 1;
            }))
            .then(Commands.literal("contacts").executes(c->{c.getSource().sendSuccess(()->Component.literal(ElectricalReadBackend.contacts(c.getSource().getLevel())),false);return 1;}))
            .then(Commands.literal("hv").then(Commands.literal("status").executes(c->{var l=c.getSource().getLevel();c.getSource().sendSuccess(()->Component.literal(HighVoltageWorld.report(l)),false);return 1;})))
            .then(Commands.literal("material").then(Commands.argument("pos",BlockPosArgument.blockPos()).executes(c->{
                var l=c.getSource().getLevel();var p=BlockPosArgument.getLoadedBlockPos(c,"pos");var s=l.getBlockState(p);
                var profile=ElectricalMaterialRegistry.profile(s);var material=ElectricalMaterialRegistry.classify(s);
                c.getSource().sendSuccess(()->Component.literal("Material "+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock())+" | "+material+" | "+profile+" | "+HighVoltageWorld.inspect(l,p)),false);return 1;
            })))
            .then(Commands.literal("source").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.literal("dc")
                    .then(Commands.argument("volts", DoubleArgumentType.doubleArg(-1000000, 1000000))
                    .then(Commands.argument("resistance", DoubleArgumentType.doubleArg(0.001, 1000))
                    .then(Commands.argument("trip_amps", DoubleArgumentType.doubleArg(0.01, 10000))
                    .executes(c -> configure(c, new SourceSettings(true, d(c,"volts"), 0, 0, 0, d(c,"resistance"), d(c,"trip_amps"))))))))
                .then(Commands.literal("ac")
                    .then(Commands.argument("rms", DoubleArgumentType.doubleArg(0, 1000000))
                    .then(Commands.argument("hz", DoubleArgumentType.doubleArg(0.1, 120))
                    .then(Commands.argument("phase", DoubleArgumentType.doubleArg(-180, 180))
                    .then(Commands.argument("resistance", DoubleArgumentType.doubleArg(0.001, 1000))
                    .then(Commands.argument("trip_amps", DoubleArgumentType.doubleArg(0.01, 10000))
                    .executes(c -> configure(c, new SourceSettings(true, 0, d(c,"rms"), d(c,"hz"), d(c,"phase"), d(c,"resistance"), d(c,"trip_amps"))))))))))
                .then(Commands.literal("grounded").executes(c->{creative(c);var s=source(c);s.earthReference(true);c.getSource().sendSuccess(s::report,false);return 1;}))
                .then(Commands.literal("floating").executes(c->{creative(c);var s=source(c);s.earthReference(false);c.getSource().sendSuccess(s::report,false);return 1;}))
                .then(Commands.literal("off").executes(c -> toggle(c, false)))
                .then(Commands.literal("on").executes(c -> toggle(c, true)))
                .then(Commands.literal("status").executes(c -> {
                    var s = source(c); c.getSource().sendSuccess(s::report, false); return 1;
                })))));
    }
    private LabCommands() {}
}
