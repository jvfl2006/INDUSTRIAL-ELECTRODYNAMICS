package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanProxyEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;

/** Only server admins may opt a machine into unauthenticated HBM radio control.
 * Radio readers are always passive and require no command. */
public final class IedRorAdminCommands {
    private IedRorAdminCommands(){}
    private static IedBaseBlockEntity machine(CommandContext<CommandSourceStack> ctx)
        throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var pos=BlockPosArgument.getLoadedBlockPos(ctx,"pos");
        var be=ctx.getSource().getLevel().getBlockEntity(pos);
        if(be instanceof LeviathanProxyEntity proxy)be=proxy.assemblyController();
        if(be instanceof LeviathanPartEntity part && part.assemblyController()!=null)
            be=part.assemblyController();
        if(be instanceof IedBaseBlockEntity result)return result;
        throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
            Component.literal("No IED radio-capable machine at the specified position")).create();
    }
    private static int enable(CommandContext<CommandSourceStack> ctx,boolean enabled)
        throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var machine=machine(ctx);
        machine.setRorControlEnabled(enabled);
        ctx.getSource().sendSuccess(()->Component.literal(
            "IED ROR control: "+(enabled?"ENABLED (any configured radio transmitter can command)":"DISABLED (read-only)")
            +" at "+machine.getBlockPos().toShortString()),true);
        return 1;
    }
    private static int inspect(CommandContext<CommandSourceStack> ctx)
        throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var machine=machine(ctx);
        var fields=IedRorBridge.functions(machine);
        ctx.getSource().sendSuccess(()->Component.literal(
            "IED ROR "+machine.getBlockPos().toShortString()+" | control="+machine.rorControlEnabled()
            +" | available: "+(fields.length==0?"none":String.join(", ",fields))),false);
        return fields.length;
    }
    public static LiteralArgumentBuilder<CommandSourceStack> tree(){
        return Commands.literal("ror").requires(s->s.hasPermission(2))
            .then(Commands.literal("inspect")
                .then(Commands.argument("pos",BlockPosArgument.blockPos()).executes(IedRorAdminCommands::inspect)))
            .then(Commands.literal("enable")
                .then(Commands.argument("pos",BlockPosArgument.blockPos()).executes(c->enable(c,true))))
            .then(Commands.literal("disable")
                .then(Commands.argument("pos",BlockPosArgument.blockPos()).executes(c->enable(c,false))));
    }
}
