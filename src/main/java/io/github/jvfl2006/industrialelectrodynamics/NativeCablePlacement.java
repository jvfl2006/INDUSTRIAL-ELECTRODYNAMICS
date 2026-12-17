package io.github.jvfl2006.industrialelectrodynamics;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Server-side hanging-cable placement for an already committed native dimension.
 * The legacy item dispatch remains until the compatibility item is replaced.
 * Selection is bound to the dimension, authority generation and device UUID. */
final class NativeCablePlacement {
    static final String KEY="IEDNativeConnection";
    record Selection(ResourceLocation dimension,UUID generation,UUID device,CableSavedState.Endpoint endpoint){
        Selection{java.util.Objects.requireNonNull(dimension);java.util.Objects.requireNonNull(generation);java.util.Objects.requireNonNull(device);java.util.Objects.requireNonNull(endpoint);}
        CompoundTag write(){var t=new CompoundTag();t.putString("Dimension",dimension.toString());t.putUUID("Generation",generation);t.putUUID("Device",device);t.put("Endpoint",endpoint.write());return t;}
        static Selection read(CompoundTag t){
            if(!t.contains("Dimension",8)||!t.hasUUID("Generation")||!t.hasUUID("Device")||!t.contains("Endpoint",10))throw new IllegalArgumentException("invalid native endpoint selection");
            var dim=ResourceLocation.tryParse(t.getString("Dimension"));if(dim==null||t.getString("Dimension").isBlank())throw new IllegalArgumentException("invalid dimension");
            return new Selection(dim,t.getUUID("Generation"),t.getUUID("Device"),CableSavedState.Endpoint.read(t.getCompound("Endpoint")));
        }
    }
    private record Resolved(Selection selection,Vec3 point,BlockPos anchor){}
    private static Resolved resolve(ServerLevel level,CableSavedState.Endpoint endpoint){
        if(endpoint.junction()!=null){
            var data=NativeAuthorityRuntime.durable(level);
            if(data==null||!data.healthy()||!NativeLoadedWorld.loaded(level,endpoint.pos()))throw new IllegalArgumentException("junction unavailable");
            var grid=data.grid();var terminal=grid.resolveCableEndpoint(endpoint);var d=grid.deviceSpec(terminal.device()).orElseThrow();
            return new Resolved(new Selection(level.dimension().location(),data.generation(),d.id(),endpoint),NativeCableJunction.point(d),endpoint.pos());
        }
        var terminal=NativeTerminalResolver.resolve(level,endpoint);
        return new Resolved(new Selection(level.dimension().location(),NativeAuthorityRuntime.durable(level).generation(),terminal.device().id(),terminal.endpoint()),terminal.point(),terminal.anchor());
    }
    static Selection select(ServerLevel level,CableSavedState.Endpoint endpoint){return resolve(level,endpoint).selection();}
    static NativeCableViewState prepare(ServerLevel level,Selection a,Selection b,NativeCableMaterial material,int color){
        var from=resolve(level,a.endpoint());var to=resolve(level,b.endpoint());
        if(!from.selection().equals(a)||!to.selection().equals(b))throw new IllegalArgumentException("stale native endpoint selection");
        return NativeCableInstallation.create(UUID.randomUUID(),a.endpoint(),b.endpoint(),from.point(),to.point(),material,color);
    }
    private static boolean queuePlacement(ServerLevel level,net.minecraft.world.entity.player.Player player,net.minecraft.world.item.ItemStack stack,
                                          NativeCableViewState view,EmbeddedPermanentGrid.Device open,BlockPos soundAt){
        int count=view.installation().count();if(!CableInventory.hasEnough(player,stack,count))return false;
        boolean creative=player.isCreative();var item=stack.getItem();
        if(!NativeAuthorityRuntime.queueNativeInstall(level,view,open,error->{
            if(error!=null){
                if(!creative)for(int left=count;left>0;left-=64){
                    var refund=new net.minecraft.world.item.ItemStack(item,Math.min(64,left));
                    var online=level.getServer().getPlayerList().getPlayer(player.getUUID());
                    if(online!=null)online.getInventory().placeItemBackInInventory(refund);
                    else net.minecraft.world.level.block.Block.popResource(level,soundAt,refund);
                }
                player.getInventory().setChanged();player.displayClientMessage(net.minecraft.network.chat.Component.literal("IED: "+error.getMessage()),true);
            }else level.playSound(null,soundAt,net.minecraft.sounds.SoundEvents.CHAIN_PLACE,net.minecraft.sounds.SoundSource.BLOCKS,.65f,1.1f);
        }))return false;
        CableInventory.consume(player,stack,count);stack.removeTagKey(KEY);stack.removeTagKey(NativeCableRoute.KEY);stack.removeTagKey("Connection");
        return true;
    }
    static InteractionResult waypoint(ServerLevel level,UseOnContext ctx){
        var player=ctx.getPlayer();var stack=ctx.getItemInHand();
        if(player==null||player.isSpectator()||!player.getAbilities().mayBuild||player.level()!=level||!level.mayInteract(player,ctx.getClickedPos())||player.getEyePosition().distanceToSqr(ctx.getClickLocation())>64)return InteractionResult.FAIL;
        var pending=stack.getTagElement(KEY);if(pending==null)return InteractionResult.PASS;
        try{
            var from=Selection.read(pending);var origin=resolve(level,from.endpoint());if(!from.equals(origin.selection()))throw new IllegalArgumentException("stale route selection");
            var material=NativeCableMaterial.fromItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
            var normal=ctx.getClickedFace().getNormal();
            var point=NativeCableRoute.snap(ctx.getClickLocation().add(normal.getX()*.08,normal.getY()*.08,normal.getZ()*.08));
            var points=new java.util.ArrayList<>(NativeCableRoute.read(stack.getTag()));points.add(point);
            var route=NativeCableRoute.plan(origin.point(),point,points,material.profile().maxSpan,NativeCableRoute.accessible(level,player,origin.anchor(),origin.anchor()));
            if(player.isShiftKeyDown()){
                if(!level.mayInteract(player,origin.anchor())||!level.mayInteract(player,from.endpoint().pos()))return InteractionResult.FAIL;
                if(from.endpoint().junction()==null){
                    var first=NativeLoadedWorld.state(level,from.endpoint().pos());
                    if(first==null||!(first.getBlock() instanceof IedTerminalProvider provider)||!provider.acceptsNativeCable(first,material))return InteractionResult.FAIL;
                }
                var open=NativeCableJunction.device(UUID.randomUUID(),point);
                int color=material.profile().insulated?0x413c31:-1;
                if(material.profile().insulated&&player.getOffhandItem().getItem() instanceof DyeItem dye){
                    var rgb=dye.getDyeColor().getTextureDiffuseColors();color=((int)(rgb[0]*255)<<16)|((int)(rgb[1]*255)<<8)|(int)(rgb[2]*255);
                }
                var view=NativeCableInstallation.routed(UUID.randomUUID(),from.endpoint(),NativeCableJunction.endpoint(open),route,material,color);
                if(!queuePlacement(level,player,stack,view,open,origin.anchor()))return InteractionResult.FAIL;
                return InteractionResult.SUCCESS;
            }
            NativeCableRoute.write(stack.getOrCreateTag(),points);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("IED: route waypoint "+points.size()),true);return InteractionResult.SUCCESS;
        }catch(IllegalArgumentException|IllegalStateException ex){return InteractionResult.FAIL;}
    }
    static InteractionResult use(ServerLevel level,IedTerminalProvider block,BlockState state,UseOnContext ctx){return use(level,block,state,ctx,false);}
    static InteractionResult use(ServerLevel level,IedTerminalProvider block,BlockState state,UseOnContext ctx,boolean forceRoute){
        var player=ctx.getPlayer();var stack=ctx.getItemInHand();var pos=ctx.getClickedPos();
        if(player==null||player.isSpectator()||!player.getAbilities().mayBuild||player.level()!=level||!level.mayInteract(player,pos)||player.getEyePosition().distanceToSqr(ctx.getClickLocation())>64)return InteractionResult.FAIL;
        final NativeCableMaterial material;
        try{material=NativeCableMaterial.fromItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));}
        catch(IllegalArgumentException ex){return InteractionResult.FAIL;}
        if(!block.acceptsNativeCable(state,material))return InteractionResult.FAIL;
        int index=block.nativeTerminalIndexAt(state,ctx.getClickLocation().subtract(pos.getX(),pos.getY(),pos.getZ()));
        if(index<0)return InteractionResult.FAIL;
        return useResolved(level,player,stack,material,new CableSavedState.Endpoint(pos,index),forceRoute);
    }
    /** C2S validated direct outlet use: do not synthesize a vanilla block hit
     * outside the collector's anchor cell. The normal durable grid and cable
     * inventory transaction is deliberately reused. */
    static InteractionResult useCollector(ServerLevel level,
            net.minecraft.server.level.ServerPlayer player,
            net.minecraft.world.InteractionHand hand,BlockPos master,int index) {
        if(!NativeAuthorityRuntime.durableOwns(level)
            || player.isSpectator() || !player.getAbilities().mayBuild
            || player.level()!=level || !level.mayInteract(player,master))return InteractionResult.FAIL;
        var stack=player.getItemInHand(hand);
        if(!(stack.getItem() instanceof NativeIndustrialCableItem))return InteractionResult.FAIL;
        var state=level.getBlockState(master);
        if(!(state.getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup)
            || !pickup.industrial || index<0 || index>=4)return InteractionResult.FAIL;
        final NativeCableMaterial material;
        try{material=NativeCableMaterial.fromItem(
             net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));}
        catch(IllegalArgumentException ex){return InteractionResult.FAIL;}
        if(!pickup.acceptsNativeCable(state,material)
           || pickup.nativeTerminal(state,index)==null)return InteractionResult.FAIL;
        return useResolved(level,player,stack,material,
            new CableSavedState.Endpoint(master,index),false);
    }

    /** Validate an attempted branch before splitting its target cable. A failed
     * draft, blocked path or insufficient spool must not mutate the live graph. */
    static boolean preflightNewJunction(ServerLevel level,net.minecraft.world.entity.player.Player player,net.minecraft.world.item.ItemStack stack,Vec3 point){
        var anchor=BlockPos.containing(point);
        if(player.isSpectator()||!player.getAbilities().mayBuild||player.level()!=level||
            !NativeLoadedWorld.loaded(level,anchor)||!level.mayInteract(player,anchor)||
            player.getEyePosition().distanceToSqr(point)>64)return false;
        try{
            var material=NativeCableMaterial.fromItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
            var pending=stack.getTagElement(KEY);
            if(pending==null)return true;
            var from=Selection.read(pending);
            if(!NativeLoadedWorld.loaded(level,from.endpoint().pos())||!level.mayInteract(player,from.endpoint().pos()))return false;
            var origin=resolve(level,from.endpoint());
            if(!origin.selection().equals(from)||!level.mayInteract(player,origin.anchor()))return false;
            if(from.endpoint().junction()==null){
                var fromState=NativeLoadedWorld.state(level,from.endpoint().pos());
                if(fromState==null||!(fromState.getBlock() instanceof IedTerminalProvider first)||!first.acceptsNativeCable(fromState,material))return false;
            }
            var route=NativeCableRoute.plan(origin.point(),point,NativeCableRoute.read(stack.getTag()),
                material.profile().maxSpan,NativeCableRoute.accessible(level,player,origin.anchor(),anchor));
            int count=Math.max(1,(int)Math.ceil(NativeCableRoute.length(route)*material.itemsPerMetre()));
            return CableInventory.hasEnough(player,stack,count);
        }catch(IllegalArgumentException|IllegalStateException ex){return false;}
    }
    static InteractionResult useJunction(ServerLevel level,net.minecraft.world.entity.player.Player player,net.minecraft.world.item.ItemStack stack,CableSavedState.Endpoint endpoint){
        if(endpoint.junction()==null||player.isSpectator()||!player.getAbilities().mayBuild||player.level()!=level)return InteractionResult.FAIL;
        try{
            var destination=resolve(level,endpoint);
            if(player.getEyePosition().distanceToSqr(destination.point())>64)return InteractionResult.FAIL;
            var material=NativeCableMaterial.fromItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
            return useResolved(level,player,stack,material,endpoint,true);
        }catch(IllegalArgumentException|IllegalStateException ex){return InteractionResult.FAIL;}
    }
    private static InteractionResult useResolved(ServerLevel level,net.minecraft.world.entity.player.Player player,net.minecraft.world.item.ItemStack stack,NativeCableMaterial material,CableSavedState.Endpoint endpoint,boolean forceRoute){
        try{
            var destination=resolve(level,endpoint);var to=destination.selection();
            if(!level.mayInteract(player,to.endpoint().pos())||!level.mayInteract(player,destination.anchor()))return InteractionResult.FAIL;
            var pending=stack.getTagElement(KEY);
            if(pending==null){
                stack.removeTagKey("Connection");stack.removeTagKey(NativeCableRoute.KEY);stack.getOrCreateTag().put(KEY,to.write());player.displayClientMessage(net.minecraft.network.chat.Component.literal("IED: select second terminal"),true);return InteractionResult.SUCCESS;
            }
            var from=Selection.read(pending);
            if(!level.hasChunkAt(from.endpoint().pos())||!level.mayInteract(player,from.endpoint().pos()))return InteractionResult.FAIL;
            var origin=resolve(level,from.endpoint());
            if(!origin.selection().equals(from)||!level.mayInteract(player,origin.anchor())||from.equals(to))return InteractionResult.FAIL;
            if(from.endpoint().junction()==null){
                var fromState=NativeLoadedWorld.state(level,from.endpoint().pos());
                if(fromState==null||!(fromState.getBlock() instanceof IedTerminalProvider first)||!first.acceptsNativeCable(fromState,material))return InteractionResult.FAIL;
            }
            int color=material.profile().insulated?0x413c31:-1;
            if(material.profile().insulated&&player.getOffhandItem().getItem() instanceof DyeItem dye){
                var rgb=dye.getDyeColor().getTextureDiffuseColors();color=((int)(rgb[0]*255)<<16)|((int)(rgb[1]*255)<<8)|(int)(rgb[2]*255);
            }
            var waypoints=NativeCableRoute.read(stack.getTag());
            var view=forceRoute||from.endpoint().junction()!=null||to.endpoint().junction()!=null||player.isShiftKeyDown()||!waypoints.isEmpty()
                ?NativeCableInstallation.routed(UUID.randomUUID(),from.endpoint(),to.endpoint(),NativeCableRoute.plan(origin.point(),destination.point(),waypoints,material.profile().maxSpan,NativeCableRoute.accessible(level,player,origin.anchor(),destination.anchor())),material,color)
                :prepare(level,from,to,material,color);
            if(!queuePlacement(level,player,stack,view,null,destination.anchor()))return InteractionResult.FAIL;
            return InteractionResult.SUCCESS;
        }catch(IllegalArgumentException|IllegalStateException ex){
            stack.removeTagKey(KEY);stack.removeTagKey(NativeCableRoute.KEY);return InteractionResult.FAIL;
        }
    }
}
