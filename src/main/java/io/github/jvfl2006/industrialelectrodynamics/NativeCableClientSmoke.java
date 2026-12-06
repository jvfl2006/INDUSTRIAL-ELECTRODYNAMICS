package io.github.jvfl2006.industrialelectrodynamics;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.DyeItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.logging.LogUtils;

/** Actual client/render-thread CI harness. It never connects in normal play. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeCableClientSmoke {
    private static final boolean ENABLED=NativePreviewPolicy.clientSmokeEnabled();
    private static final Map<UUID,Integer> DRAWN=new HashMap<>();
    private static int phase,ticks,settle;
    private static UUID routed;
    private static final String IMAGE="ied-cable-client-smoke.png";
    public static void drawn(UUID id,int color){if(ENABLED)DRAWN.put(id,color&0xffffff);}
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!ENABLED||event.phase!=TickEvent.Phase.END||phase==9)return;
        var mc=Minecraft.getInstance();
        try{
            require(++ticks<6000,"client fixture timeout phase "+phase);
            if(phase==0){
                if(mc.getOverlay()!=null||mc.screen==null){settle=0;return;}
                if(++settle<40)return;
                // Forge may replace the title screen with its first-run mod
                // warning. This isolated client always connects to loopback.
                LogUtils.getLogger().info("IED_CABLE_CLIENT_CONNECT: screen="+mc.screen.getClass().getName());
                ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25570"),new ServerData("IED graphical fixture","127.0.0.1:25570",false),false);
                phase=1;settle=0;return;
            }
            if(mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen)throw new IllegalStateException("loopback client disconnected: "+mc.screen.getTitle().getString());
            if(mc.level==null||mc.player==null||mc.gameMode==null||mc.screen!=null)return;
            NativeHangingCableEntity hanging=null,route=null;
            for(var entity:mc.level.entitiesForRendering())if(entity instanceof NativeHangingCableEntity cable&&cable.visual()!=null){
                if(cable.visual().routed())route=cable;else hanging=cable;
            }
            if(hanging==null||route==null)return;
            if(phase==1){
                if(!mc.player.getMainHandItem().is(Items.RED_DYE)||!DRAWN.containsKey(hanging.getUUID())||!DRAWN.containsKey(route.getUUID()))return;
                if(mc.player.distanceToSqr(route)>36)return;
                routed=route.getUUID();require((route.visual().color()&0xffffff)==0x3355dd,"original routed color not synchronized");
                require(mc.gameMode.interact(mc.player,route,InteractionHand.MAIN_HAND).consumesAction(),"client interaction did not consume");
                phase=2;return;
            }
            if(!route.getUUID().equals(routed))return;
            var dye=((DyeItem)Items.RED_DYE).getDyeColor().getTextureDiffuseColors();
            int expected=((int)(dye[0]*255)<<16)|((int)(dye[1]*255)<<8)|(int)(dye[2]*255);
            if(phase==2){
                if((route.visual().color()&0xffffff)!=expected||!Integer.valueOf(expected).equals(DRAWN.get(routed)))return;
                if(++settle<20)return;
                Screenshot.grab(mc.gameDirectory,IMAGE,mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED screenshot: "+msg.getString()));
                phase=3;return;
            }
            if(phase==3){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve(IMAGE);
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                LogUtils.getLogger().info("IED_CABLE_CLIENT_PASS: actual chunk mesh render for both cable forms, server interaction, red frame and screenshot");
                phase=9;mc.stop();
            }
        }catch(Exception|LinkageError ex){
            phase=9;LogUtils.getLogger().error("IED_CABLE_CLIENT_FAIL",ex);mc.stop();
        }
    }
}
