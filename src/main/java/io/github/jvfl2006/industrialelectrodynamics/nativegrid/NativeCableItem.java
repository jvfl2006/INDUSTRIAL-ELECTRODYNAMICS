package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import java.util.UUID;

/** Own vanilla Item placement, not a WireItem and not an entity spawn. Creative prototype only. */
final class NativeCableItem extends Item {
    private final CableProfile profile;
    NativeCableItem(Properties p,CableProfile profile){super(p);this.profile=profile;}
    @Override public InteractionResult useOn(UseOnContext c){
        var player=c.getPlayer();var l=c.getLevel();var pos=c.getClickedPos();
        if(!(l.getBlockEntity(pos) instanceof NativeDeviceEntity e))return InteractionResult.PASS;
        if(l.isClientSide)return InteractionResult.SUCCESS;
        if(!(l instanceof ServerLevel server)||player==null||!player.isCreative()||!player.hasPermissions(2)||!l.mayInteract(player,pos))return InteractionResult.FAIL;
        var tag=c.getItemInHand().getOrCreateTag();String dim=server.dimension().location().toString();
        int index=e.kind().terminals==1?0:c.getClickLocation().x-pos.getX()>=.5?0:1;
        try{
            e.ensureRegistered();var data=NativeGridSavedData.open(server);var g=data.grid();
            UUID endpoint=e.terminal(index);
            if(!tag.hasUUID("NativeStart")||!dim.equals(tag.getString("NativeDimension"))){
                tag.putUUID("NativeStart",endpoint);tag.putString("NativeDimension",dim);
                player.displayClientMessage(Component.literal("Selected terminal "+index+"; select second terminal"),true);
            }else{
                var start=tag.getUUID("NativeStart");tag.remove("NativeStart");tag.remove("NativeDimension");
                var terminal=g.terminal(start).orElseThrow(()->new IllegalArgumentException("First terminal no longer exists"));
                var p=terminal.point();if(!l.mayInteract(player,BlockPos.containing(p.x(),p.y()-1,p.z())))return InteractionResult.FAIL;
                var existing=g.cables().stream().filter(w->w.a().equals(start)&&w.b().equals(endpoint)||w.a().equals(endpoint)&&w.b().equals(start)).toList();
                if(player.isShiftKeyDown()){
                    existing.forEach(w->g.removeCable(w.id()));data.setDirty();
                    player.displayClientMessage(Component.literal("Removed "+existing.size()+" native cable(s)"),true);
                }else{
                    if(!existing.isEmpty())throw new IllegalArgumentException("Already connected");
                    var id=UUID.randomUUID();g.addCable(new NativeGrid.Cable(id,start,endpoint,profile,20,false,false,0));data.setDirty();
                    player.displayClientMessage(Component.literal(String.format(java.util.Locale.ROOT,"Native cable %.2f m",g.geometry(id).length())),true);
                }
            }
            return InteractionResult.CONSUME;
        }catch(IllegalArgumentException|IllegalStateException ex){
            player.displayClientMessage(Component.literal("Native cable: "+ex.getMessage()),true);return InteractionResult.FAIL;
        }
    }
}
