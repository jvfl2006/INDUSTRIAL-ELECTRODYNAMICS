package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.CablePlacementPlan;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.WireEndpointType;
import org.patryk3211.powergrid.electricity.wire.WireItem;
import org.patryk3211.powergrid.electricity.wire.registry.WireRegistry;
import org.patryk3211.powergrid.utility.Lang;

/** IED-owned normal hanging cable installation. The IED entity still uses a compatibility superclass;
 * routed/external wire operations still use legacy APIs.
 * Keep the old Connection NBT so existing in-progress placements stay readable. */
final class IedCablePlacement {
    private IedCablePlacement(){}
    // null explicitly means the existing compatibility path must handle this click.
    static InteractionResult use(IedElectricBlock block,BlockState state,UseOnContext context){
        var stack=context.getItemInHand();
        // A fenced dimension must never fall through to legacy placement, even
        // for an unsupported cable or a routed/alternate placement request.
        if(context.getLevel() instanceof ServerLevel level&&NativeAuthorityRuntime.suppressed(level))return useNative(level,block,state,context);
        if(!(stack.getItem() instanceof IndustrialCableItem))return null;
        var pos=context.getClickedPos();
        int terminal=block.terminalIndexAt(state,context.getClickLocation().subtract(pos.getX(),pos.getY(),pos.getZ()));
        if(terminal<0)return null;
        if(!block.accepts(stack))return fail(context,"message.connection_incorrect_wire_type");
        var to=new BlockWireEndpoint(pos,terminal);
        if(!stack.hasTag()||!stack.getTag().contains("Connection")){
            stack.getOrCreateTag().put("Connection",to.serialize());
            IElectric.sendMessage(context,Lang.translate("message.connection_next").style(ChatFormatting.GRAY).component());
            return InteractionResult.SUCCESS;
        }
        var endpoint=WireEndpointType.deserialize(stack.getTagElement("Connection"));
        if(endpoint==null)return InteractionResult.FAIL;
        if(!(endpoint instanceof BlockWireEndpoint from)||WireItem.alternateWirePlacement(context.getPlayer()))return null;
        var result=place(from,to,context);
        if(result.consumesAction())stack.removeTagKey("Connection");
        return result;
    }
    static InteractionResult useNative(ServerLevel level,IedTerminalProvider block,BlockState state,UseOnContext context){
        if(context.getPlayer()==null||WireItem.alternateWirePlacement(context.getPlayer()))return InteractionResult.FAIL;
        return NativeCablePlacement.use(level,block,state,context);
    }
    private static InteractionResult place(BlockWireEndpoint from,BlockWireEndpoint to,UseOnContext ctx){
        var world=ctx.getLevel();var stack=ctx.getItemInHand();
        if(!world.hasChunkAt(from.getPos())||!world.hasChunkAt(to.getPos()))
            return fail(ctx,"message.connection_failed");
        var a=from.getElectricBehaviour(world);var b=to.getElectricBehaviour(world);
        if(a==null||b==null||!a.hasTerminal(from.getTerminal())||!b.hasTerminal(to.getTerminal()))
            return fail(ctx,"message.connection_failed");
        var na=from.getNode(world);var nb=to.getNode(world);
        if(na==null||nb==null||na==nb)return fail(ctx,"message.connection_failed");
        if(a.hasConnection(from,to)||b.hasConnection(to,from))return fail(ctx,"message.connection_exists");
        var entry=WireRegistry.forItem(world,stack.getItem());
        if(entry==null)return fail(ctx,"message.connection_failed");
        var pa=from.getExactPosition(world);var pb=to.getExactPosition(world);
        CablePlacementPlan plan;
        try{plan=CablePlacementPlan.plan(pa.distanceTo(pb),entry.maximumLength(),entry.itemsPerMeter());}
        catch(IllegalArgumentException ex){return fail(ctx,"message.connection_too_long");}
        if(!CableInventory.hasEnough(ctx.getPlayer(),stack,plan.items()))
            return fail(ctx,"message.connection_missing_items");
        if(world.isClientSide)return InteractionResult.SUCCESS;
        if(!(world instanceof ServerLevel level)||!level.getServer().isSameThread())
            return fail(ctx,"message.connection_failed");
        var entity=IedHangingCableEntity.create(level,from,to,new ItemStack(stack.getItemHolder(),plan.items()));
        if(ctx.getPlayer()!=null&&entry.colorable()&&ctx.getPlayer().getOffhandItem().getItem() instanceof DyeItem dye)
            entity.setColor(dye.getDyeColor());
        if(!level.tryAddFreshEntityWithPassengers(entity))return fail(ctx,"message.connection_failed");
        if(ctx.getPlayer()==null||!ctx.getPlayer().isCreative())CableInventory.consume(ctx.getPlayer(),stack,plan.items());
        WorldTopologyRuntime.changed(level);
        return InteractionResult.SUCCESS;
    }
    private static InteractionResult fail(UseOnContext ctx,String key){
        IElectric.sendMessage(ctx,Lang.translate(key).style(ChatFormatting.RED).component());
        return InteractionResult.FAIL;
    }
}
