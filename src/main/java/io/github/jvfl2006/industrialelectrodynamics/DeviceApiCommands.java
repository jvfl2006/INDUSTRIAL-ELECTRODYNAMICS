package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess;
import io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.*;
import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Location;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.TreeMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;

final class DeviceApiCommands {
    private DeviceApiCommands(){}
    private static DeviceReadAccess api(CommandContext<CommandSourceStack> c){return ElectricalReadBackend.open(c.getSource().getLevel());}
    private static Location location(CommandContext<CommandSourceStack> c){
        var p=BlockPosArgument.getBlockPos(c,"pos");var l=c.getSource().getLevel();
        return new Location(l.dimension().location().toString(),p.getX(),p.getY(),p.getZ());
    }
    private static int reply(CommandContext<CommandSourceStack> c,String text){c.getSource().sendSuccess(()->Component.literal(text),false);return 1;}
    private static String number(OptionalDouble v){return v.isPresent()?String.format(Locale.ROOT,"%.6g",v.getAsDouble()):"unavailable";}
    static LiteralArgumentBuilder<CommandSourceStack> device(){
        return Commands.literal("device").then(Commands.argument("pos",BlockPosArgument.blockPos()).executes(c->{
            var d=api(c).device(location(c));var s=new StringBuilder("IED API | ").append(d.kind()).append(" | ").append(d.residency()).append(" | ").append(d.origin()).append(" | terminals=").append(d.terminalCount());
            new TreeMap<>(d.numbers()).forEach((k,v)->s.append("\n").append(k).append(" = ").append(String.format(Locale.ROOT,"%.8g",v)));
            new TreeMap<>(d.flags()).forEach((k,v)->s.append("\n").append(k).append(" = ").append(v));
            new TreeMap<>(d.text()).forEach((k,v)->s.append("\n").append(k).append(" = ").append(v));
            api(c).numericalDiagnostic(location(c)).ifPresent(n->s.append("\nNumerical suspension | ").append(n.reason())
                .append(" | representative=").append(n.representative()).append(" | gameTick=").append(n.gameTick())
                .append(" | attempted/planned substeps=").append(n.attemptedSubsteps()).append("/").append(n.plannedSubsteps())
                .append(" | iterations=").append(n.iterations()).append(" | residual=").append(number(n.residual()))
                .append("\nEquipment: ").append(n.equipment()).append(" | recovery=").append(n.recovery())
                .append(" (diagnostic only; -1 means unavailable)"));
            return reply(c,s.toString());
        }));
    }
    static LiteralArgumentBuilder<CommandSourceStack> terminal(){
        return Commands.literal("terminal").then(Commands.argument("pos",BlockPosArgument.blockPos())
            .then(Commands.argument("index",IntegerArgumentType.integer(0,1024)).executes(c->{
                var t=api(c).terminal(new TerminalRef(location(c),IntegerArgumentType.getInteger(c,"index")));
                return reply(c,"IED API terminal "+t.terminal().index()+" | "+t.state()+" | instantaneous reference voltage: "+number(t.instantaneousVolts())+" V (not RMS)");
            })));
    }
    static LiteralArgumentBuilder<CommandSourceStack> cables(){
        return Commands.literal("cables").then(Commands.argument("pos",BlockPosArgument.blockPos()).executes(c->{
            var d=api(c).cables(location(c));if(!d.graphAvailable())return reply(c,"IED API | native graph unavailable");
            var s=new StringBuilder("IED API | saved transmission parts at block: ").append(d.matchingParts());
            int n=0;for(var p:d.parts()){
                if(n++>=12)break;
                s.append("\n").append(p.a().map(DeviceApiCommands::address).orElse("other endpoint")).append(" -> ")
                    .append(p.b().map(DeviceApiCommands::address).orElse("other endpoint")).append(" | ")
                    .append(p.ownerLoaded()?"loaded":"detached").append(" | ").append(p.resolved()?p.converged()?"solved":"not converged":"unresolved")
                    .append(" | R=").append(number(p.resistanceOhms())).append(" ohm | instant I=").append(number(p.instantaneousAmps()))
                    .append(" A | instant drop=").append(number(p.instantaneousDropVolts())).append(" V | T=").append(number(p.temperatureC()))
                    .append(" C | ").append(p.profile().orElse("profile unavailable"));
            }
            if(d.matchingParts()>12)s.append("\nOutput capped at 12 parts; API returns up to 64.");
            return reply(c,s.toString());
        }));
    }
    private static String address(TerminalRef t){var l=t.location();return l.x()+","+l.y()+","+l.z()+"#"+t.index();}
    static LiteralArgumentBuilder<CommandSourceStack> graph(){
        return Commands.literal("graph").executes(c->{
            var g=api(c).graph();if(!g.available())return reply(c,"IED API | native graph unavailable");
            return reply(c,"IED API | native transmission parts: "+g.parts()+" | resolved: "+g.resolvedParts()+
                " | unresolved: "+(g.parts()-g.resolvedParts())+" | loaded owners: "+g.loadedParts()+
                " | external nodes: "+g.externalNodes()+" | bound: "+g.boundNodes()+
                "\nMembership is not proof of energization; use source/device/terminal/cables.");
        });
    }
}
