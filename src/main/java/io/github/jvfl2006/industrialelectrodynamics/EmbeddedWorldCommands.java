package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import java.util.function.Supplier;

final class EmbeddedWorldCommands {
    private EmbeddedWorldCommands(){}
    private static int report(CommandSourceStack source,Supplier<String> action){
        try{String result=action.get();source.sendSuccess(()->Component.literal(result),false);return 1;}
        catch(RuntimeException|LinkageError ex){
            source.sendFailure(Component.literal("IED isolated world bridge: "+ex.getMessage()));return 0;
        }
    }
    private static LiteralArgumentBuilder<CommandSourceStack> dm300(){
        var root=Commands.literal("dm300");
        var mode=Commands.argument("mode",com.mojang.brigadier.arguments.StringArgumentType.word());
        var red=Commands.argument("red",BlockPosArgument.blockPos());
        var ri=Commands.argument("ri",IntegerArgumentType.integer(0,31));
        var black=Commands.argument("black",BlockPosArgument.blockPos());
        var bi=Commands.argument("bi",IntegerArgumentType.integer(0,31));
        bi.executes(c->report(c.getSource(),()->EmbeddedWorldBridge.connectDM300(c.getSource().getLevel(),UuidArgument.getUuid(c,"id"),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"mode"),BlockPosArgument.getBlockPos(c,"red"),IntegerArgumentType.getInteger(c,"ri"),BlockPosArgument.getBlockPos(c,"black"),IntegerArgumentType.getInteger(c,"bi"),null)));
        bi.then(Commands.argument("cable",UuidArgument.uuid()).executes(c->report(c.getSource(),()->EmbeddedWorldBridge.connectDM300(c.getSource().getLevel(),UuidArgument.getUuid(c,"id"),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"mode"),BlockPosArgument.getBlockPos(c,"red"),IntegerArgumentType.getInteger(c,"ri"),BlockPosArgument.getBlockPos(c,"black"),IntegerArgumentType.getInteger(c,"bi"),UuidArgument.getUuid(c,"cable")))));
        root.then(Commands.literal("probe").then(Commands.argument("id",UuidArgument.uuid()).then(mode.then(red.then(ri.then(black.then(bi)))))));
        root.then(Commands.literal("clamp").then(Commands.argument("id",UuidArgument.uuid()).then(Commands.argument("mode",com.mojang.brigadier.arguments.StringArgumentType.word()).then(Commands.argument("cable",UuidArgument.uuid()).executes(c->report(c.getSource(),()->EmbeddedWorldBridge.connectDM300(c.getSource().getLevel(),UuidArgument.getUuid(c,"id"),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"mode"),null,0,null,0,UuidArgument.getUuid(c,"cable"))))))));
        root.then(Commands.literal("read").then(Commands.argument("id",UuidArgument.uuid()).executes(c->report(c.getSource(),()->EmbeddedWorldBridge.readDM300(c.getSource().getLevel(),UuidArgument.getUuid(c,"id"))))));
        root.then(Commands.literal("stop").then(Commands.argument("id",UuidArgument.uuid()).executes(c->report(c.getSource(),()->EmbeddedWorldBridge.stopDM300(c.getSource().getLevel(),UuidArgument.getUuid(c,"id"))))));
        return root;
    }
    static LiteralArgumentBuilder<CommandSourceStack> tree(){
        return Commands.literal("world").requires(s->s.hasPermission(2))
            .then(Commands.literal("authority")
                .then(Commands.literal("trial").then(Commands.argument("ticks",IntegerArgumentType.integer(1,200)).executes(c->report(c.getSource(),()->NativeAuthorityRuntime.request(c.getSource().getLevel(),IntegerArgumentType.getInteger(c,"ticks"),128)))))
                .then(Commands.literal("status").executes(c->report(c.getSource(),()->NativeAuthorityRuntime.status(c.getSource().getLevel()))))
                .then(Commands.literal("cancel").executes(c->report(c.getSource(),()->NativeAuthorityRuntime.cancel(c.getSource().getLevel())))))
            .then(Commands.literal("topology").executes(c->report(c.getSource(),()->WorldTopologyRuntime.status(c.getSource().getLevel()))))
            .then(Commands.literal("preflight").executes(c->{
                var source=c.getSource();
                try{
                    var result=EmbeddedWorldBridge.preflight(source.getLevel());
                    if(result.problems()>0){source.sendFailure(Component.literal(result.summary()));return 0;}
                    source.sendSuccess(()->Component.literal(result.summary()),false);return 1;
                }catch(RuntimeException|LinkageError ex){
                    source.sendFailure(Component.literal("IED topology preflight failed: "+ex.getMessage()));return 0;
                }
            }))
            .then(Commands.literal("prepare").executes(c->report(c.getSource(),()->EmbeddedWorldBridge.prepareCheckpoint(c.getSource().getLevel()))))
            .then(Commands.literal("capture").then(Commands.argument("pos",BlockPosArgument.blockPos()).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.capture(c.getSource().getLevel(),BlockPosArgument.getBlockPos(c,"pos"))))))
            .then(Commands.literal("run").then(Commands.argument("ticks",IntegerArgumentType.integer(1,200)).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.run(c.getSource().getLevel(),IntegerArgumentType.getInteger(c,"ticks"),128)))
                .then(Commands.argument("substeps",IntegerArgumentType.integer(1,256)).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.run(c.getSource().getLevel(),IntegerArgumentType.getInteger(c,"ticks"),IntegerArgumentType.getInteger(c,"substeps")))))))
            .then(Commands.literal("status").executes(c->report(c.getSource(),()->EmbeddedWorldBridge.status(c.getSource().getLevel()))))
            .then(Commands.literal("device").then(Commands.argument("pos",BlockPosArgument.blockPos()).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.observeDevice(c.getSource().getLevel(),BlockPosArgument.getBlockPos(c,"pos"))))))
            .then(Commands.literal("tesla").then(Commands.argument("pos",BlockPosArgument.blockPos())
                .then(Commands.argument("enabled",com.mojang.brigadier.arguments.BoolArgumentType.bool()).executes(c->
                    report(c.getSource(),()->EmbeddedWorldBridge.commandTesla(c.getSource().getLevel(),BlockPosArgument.getBlockPos(c,"pos"),
                        com.mojang.brigadier.arguments.BoolArgumentType.getBool(c,"enabled")))))))
            .then(Commands.literal("switch").then(Commands.argument("pos",BlockPosArgument.blockPos())
                .then(Commands.argument("close",com.mojang.brigadier.arguments.BoolArgumentType.bool())
                .then(Commands.argument("reset",com.mojang.brigadier.arguments.BoolArgumentType.bool())
                .then(Commands.argument("amps",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(1)).executes(c->
                    report(c.getSource(),()->EmbeddedWorldBridge.commandSwitch(c.getSource().getLevel(),BlockPosArgument.getBlockPos(c,"pos"),
                        com.mojang.brigadier.arguments.BoolArgumentType.getBool(c,"close"),com.mojang.brigadier.arguments.BoolArgumentType.getBool(c,"reset"),
                        com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"amps")))))))))
            .then(Commands.literal("resistor").then(Commands.argument("pos",BlockPosArgument.blockPos())
                .then(Commands.argument("ohms",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(.000001)).executes(c->
                    report(c.getSource(),()->EmbeddedWorldBridge.configureResistor(c.getSource().getLevel(),BlockPosArgument.getBlockPos(c,"pos"),
                        com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"ohms")))))))
            .then(Commands.literal("source_dc").then(Commands.argument("pos",BlockPosArgument.blockPos())
                .then(Commands.argument("volts",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(-1000000,1000000))
                .then(Commands.argument("ohms",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(.001,1000))
                .then(Commands.argument("trip",com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(.01,10000)).executes(c->
                    report(c.getSource(),()->EmbeddedWorldBridge.configureSource(c.getSource().getLevel(),BlockPosArgument.getBlockPos(c,"pos"),
                        com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"volts"),0,0,0,
                        com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"ohms"),
                        com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c,"trip"),true))))))))
            .then(Commands.literal("voltage").then(Commands.argument("pos",BlockPosArgument.blockPos())
                .then(Commands.argument("a",IntegerArgumentType.integer(0,31)).then(Commands.argument("b",IntegerArgumentType.integer(0,31)).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.voltage(c.getSource().getLevel(),BlockPosArgument.getBlockPos(c,"pos"),
                    IntegerArgumentType.getInteger(c,"a"),IntegerArgumentType.getInteger(c,"b"))))))))
            .then(Commands.literal("cables").then(Commands.argument("pos",BlockPosArgument.blockPos()).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.cables(c.getSource().getLevel(),BlockPosArgument.getBlockPos(c,"pos"))))))
            .then(Commands.literal("current").then(Commands.argument("id",UuidArgument.uuid()).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.current(c.getSource().getLevel(),UuidArgument.getUuid(c,"id"))))))
            .then(dm300())
            .then(Commands.literal("monitor").then(Commands.argument("id",UuidArgument.uuid()).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.monitor(c.getSource().getLevel(),UuidArgument.getUuid(c,"id"))))))
            .then(Commands.literal("meter").then(Commands.argument("id",UuidArgument.uuid()).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.meter(c.getSource().getLevel(),UuidArgument.getUuid(c,"id"))))))
            .then(Commands.literal("unmonitor").then(Commands.argument("id",UuidArgument.uuid()).executes(c->
                report(c.getSource(),()->EmbeddedWorldBridge.stopMonitor(c.getSource().getLevel(),UuidArgument.getUuid(c,"id"))))))
            .then(Commands.literal("clear").executes(c->report(c.getSource(),()->{
                EmbeddedWorldBridge.clear(c.getSource().getLevel());return "IED isolated copy cleared; live networks untouched.";
            })));
    }
}
