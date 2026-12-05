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
    private record Resolved(Selection selection,Vec3 point){}
    private static Resolved resolve(ServerLevel level,CableSavedState.Endpoint endpoint){
        var data=NativeAuthorityRuntime.durable(level);
        if(data==null||!data.healthy()||!level.hasChunkAt(endpoint.pos()))throw new IllegalArgumentException("native endpoint unavailable");
        var state=level.getBlockState(endpoint.pos());
        if(!(state.getBlock() instanceof IedTerminalProvider block)||!(level.getBlockEntity(endpoint.pos()) instanceof IedElectricBlockEntity entity))throw new IllegalArgumentException("not a native terminal block");
        var spec=NativeAuthorityRuntime.controlTarget(level,entity);
        if(endpoint.terminal()>=EmbeddedPersistentGridDevice.terminals(spec.type()))throw new IllegalArgumentException("terminal outside native device");
        var terminal=block.nativeTerminal(state,endpoint.terminal());
        if(terminal==null)throw new IllegalArgumentException("missing native geometry");
        var p=endpoint.pos();var point=terminal.getOrigin().add(p.getX(),p.getY(),p.getZ());
        return new Resolved(new Selection(level.dimension().location(),data.generation(),spec.id(),endpoint),point);
    }
    static Selection select(ServerLevel level,CableSavedState.Endpoint endpoint){return resolve(level,endpoint).selection();}
    static NativeCableViewState prepare(ServerLevel level,Selection a,Selection b,NativeCableMaterial material,int color){
        var from=resolve(level,a.endpoint());var to=resolve(level,b.endpoint());
        if(!from.selection().equals(a)||!to.selection().equals(b))throw new IllegalArgumentException("stale native endpoint selection");
        return NativeCableInstallation.create(UUID.randomUUID(),a.endpoint(),b.endpoint(),from.point(),to.point(),material,color);
    }
    static InteractionResult use(ServerLevel level,IedElectricBlock block,BlockState state,UseOnContext ctx){
        var player=ctx.getPlayer();var stack=ctx.getItemInHand();var pos=ctx.getClickedPos();
        if(player==null||player.isSpectator()||!player.getAbilities().mayBuild||!level.mayInteract(player,pos)||!block.accepts(stack))return InteractionResult.FAIL;
        if(!(stack.getItem() instanceof IndustrialCableItem item))return InteractionResult.FAIL;
        int index=block.nativeTerminalIndexAt(state,ctx.getClickLocation().subtract(pos.getX(),pos.getY(),pos.getZ()));
        if(index<0)return InteractionResult.FAIL;
        try{
            var to=select(level,new CableSavedState.Endpoint(pos,index));
            var pending=stack.getTagElement(KEY);
            if(pending==null){
                stack.removeTagKey("Connection");stack.getOrCreateTag().put(KEY,to.write());return InteractionResult.SUCCESS;
            }
            var from=Selection.read(pending);
            if(!level.hasChunkAt(from.endpoint().pos())||!level.mayInteract(player,from.endpoint().pos()))return InteractionResult.FAIL;
            var fromState=level.getBlockState(from.endpoint().pos());
            if(!(fromState.getBlock() instanceof IedElectricBlock first)||!first.accepts(stack))return InteractionResult.FAIL;
            int color=-1;
            if(item.profile.insulated&&player.getOffhandItem().getItem() instanceof DyeItem dye){
                var rgb=dye.getDyeColor().getTextureDiffuseColors();color=((int)(rgb[0]*255)<<16)|((int)(rgb[1]*255)<<8)|(int)(rgb[2]*255);
            }
            var view=prepare(level,from,to,NativeCableMaterial.of(item.profile),color);
            int count=view.installation().count();
            if(!CableInventory.hasEnough(player,stack,count))return InteractionResult.FAIL;
            if(!NativeAuthorityRuntime.installNativeCable(level,view))return InteractionResult.FAIL;
            CableInventory.consume(player,stack,count);stack.removeTagKey(KEY);stack.removeTagKey("Connection");
            return InteractionResult.SUCCESS;
        }catch(IllegalArgumentException|IllegalStateException ex){
            // No fallback to Power Grid in a native dimension. Clear only native
            // selection so a moved/replaced endpoint can be chosen afresh.
            stack.removeTagKey(KEY);return InteractionResult.FAIL;
        }
    }
}
