package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class RuntimeApiCommands {
    private RuntimeApiCommands(){}
    private static RuntimeReadAccess api(CommandContext<CommandSourceStack> c){return ElectricalReadBackend.open(c.getSource().getLevel());}
    private static int reply(CommandContext<CommandSourceStack> c,String s){c.getSource().sendSuccess(()->Component.literal(s),false);return 1;}
    static LiteralArgumentBuilder<CommandSourceStack> meter(){
        return Commands.literal("meter").executes(c->{
            if(!(c.getSource().getEntity() instanceof ServerPlayer p))return reply(c,"IED API meter requires a player.");
            var m=api(c).instrument(p.getUUID());
            if(m.isEmpty())return reply(c,"IED API meter: no recent held-instrument publication.");
            var r=m.get();return reply(c,"IED API DM-300 | "+r.mode()+" | "+r.status()+" | tick "+r.gameTick()+
                " | value="+(r.value().isPresent()?Double.toString(r.value().getAsDouble()):"unavailable")+" | "+r.metrics());
        });
    }
    static LiteralArgumentBuilder<CommandSourceStack> events(){
        return Commands.literal("events").executes(c->{
            var log=api(c).events();var out=new StringBuilder("IED API events | enabled=").append(log.enabled())
                .append(" | retained=").append(log.events().size()).append(" | discarded=").append(log.discarded());
            var list=log.events();
            for(int i=Math.max(0,list.size()-12);i<list.size();i++){
                var e=list.get(i);
                out.append(String.format(Locale.ROOT,"\n%d %s (%.2f, %.2f, %.2f) J=%s",e.gameTick(),e.kind(),e.x(),e.y(),e.z(),
                    e.joules().isPresent()?Double.toString(e.joules().getAsDouble()):"n/a"));
            }
            return reply(c,out.toString());
        }).then(Commands.literal("start").executes(c->{RuntimeTelemetry.enable(c.getSource().getLevel(),true);return reply(c,"IED API event journal enabled (1024 entries).");}))
          .then(Commands.literal("stop").executes(c->{RuntimeTelemetry.enable(c.getSource().getLevel(),false);return reply(c,"IED API event journal disabled and cleared.");}));
    }
}
