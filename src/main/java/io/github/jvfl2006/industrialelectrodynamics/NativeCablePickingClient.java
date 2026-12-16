package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.visual.CableRaycast;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Preserve vanilla block/entity precedence and replace only an actual closer cable face hit. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeCablePickingClient {
    private NativeCablePickingClient(){}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void input(InputEvent.InteractionKeyMappingTriggered event){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||mc.screen!=null||mc.gameMode==null)return;
        // The handheld radio owns a use click even when a train seat or a
        // targeted interactive block would otherwise consume vanilla item use.
        if(event.isUseItem() && !mc.player.isSpectator() &&
             mc.player.getItemInHand(event.getHand()).getItem() instanceof PortableRadioItem) {
            PortableRadioNetwork.request(event.getHand(),PortableRadioNetwork.OPEN,"");
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        // Oversized monolithic collector is outside vanilla voxel picking:
        // handle both GUI and cable clicks, using an authenticated C2S packet.
        if(event.isUseItem() &&
             IndustrialCollectorPickingClient.interact(mc,event.getHand(),1)) {
            event.setCanceled(true);
            event.setSwingHand(true);
            return;
        }
        mc.gameRenderer.pick(1);pick(mc,1);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void frame(RenderGuiEvent.Pre event){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||mc.screen!=null||mc.gameMode==null)return;
        if(mc.hitResult instanceof EntityHitResult old&&old.getEntity() instanceof NativeHangingCableEntity)mc.gameRenderer.pick(event.getPartialTick());
        pick(mc,event.getPartialTick());
    }
    private static void pick(Minecraft mc,float partial){
        if(mc.getCameraEntity()!=mc.player||mc.player.isSpectator())return;
        var player=mc.player;var eye=player.getEyePosition(partial);double reach=player.getEntityReach();
        var end=eye.add(player.getViewVector(partial).scale(reach));
        var block=player.pick(reach,partial,false);
        if(block.getType()!=HitResult.Type.MISS)end=block.getLocation();
        var previous=mc.hitResult;
        double best=eye.distanceToSqr(end);
        if(previous!=null&&previous.getType()!=HitResult.Type.MISS)best=Math.min(best,eye.distanceToSqr(previous.getLocation()));
        NativeHangingCableEntity selected=null;Vec3 point=null;
        for(var cable:mc.level.getEntitiesOfClass(NativeHangingCableEntity.class,new AABB(eye,end).inflate(1))){
            var v=cable.visual();if(v==null||cable.isRemoved())continue;
            var hit=CableRaycast.pick(v,eye,end,!Minecraft.useFancyGraphics());if(hit.isEmpty())continue;
            double d=eye.distanceToSqr(hit.get().point());if(d>=best)continue;
            best=d;selected=cable;point=hit.get().point();
        }
        if(selected!=null){mc.hitResult=new EntityHitResult(selected,point);mc.crosshairPickEntity=selected;}
    }
    @SubscribeEvent public static void terminal(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||mc.screen!=null||mc.options.hideGui)return;
        if(!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        var state=mc.level.getBlockState(hit.getBlockPos());
        if(!(state.getBlock() instanceof IedTerminalProvider provider))return;
        var pos=hit.getBlockPos();int index=provider.nativeTerminalIndexAt(state,hit.getLocation().subtract(pos.getX(),pos.getY(),pos.getZ()));
        if(index<0)return;var box=provider.nativeTerminal(state,index);if(box==null)return;
        var text=box.getName();var g=event.getGuiGraphics();int x=mc.getWindow().getGuiScaledWidth()/2,y=mc.getWindow().getGuiScaledHeight()/2+12;
        int w=mc.font.width(text);g.fill(x-w/2-5,y-3,x+(w+1)/2+5,y+11,0xd010181c);
        g.drawString(mc.font,text,x-w/2,y,0xff000000|box.getColor(),true);
    }
}
