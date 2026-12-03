package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class DM300Client {
    private static CompoundTag latest=new CompoundTag(), frozen=new CompoundTag();
    private static int slot=-1;private static long received;
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static final ArrayDeque<Double> history=new ArrayDeque<>();
    private static boolean holding;
    private static long beep,lastSample=Long.MIN_VALUE;
    static void receive(DM300Network.Snapshot m){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
        if(m.open()){open(m.slot());return;}
        if(m.data()==null||m.slot()<0||(m.slot()>=36&&m.slot()!=40))return;
        var selected=mc.player.getInventory().getItem(m.slot());if(!(selected.getItem() instanceof DM300Item))return;
        var selectedTag=DM300Item.data(selected);if(selectedTag.hasUUID("instrument")&&m.data().hasUUID("instrument")&&!selectedTag.getUUID("instrument").equals(m.data().getUUID("instrument")))return;
        if(world!=mc.level||slot!=m.slot()||!latest.getString("mode").equals(m.data().getString("mode"))||latest.getLong("session")!=m.data().getLong("session")||latest.getDouble("tc")!=m.data().getDouble("tc")||latest.getDouble("tp")!=m.data().getDouble("tp")){
            history.clear();frozen=new CompoundTag();holding=false;lastSample=Long.MIN_VALUE;
        }
        world=mc.level;slot=m.slot();latest=m.data();received=System.nanoTime();
        if(latest.getBoolean("valid")){if(latest.getLong("sample")!=lastSample){lastSample=latest.getLong("sample");history.addLast(latest.getDouble("value"));while(history.size()>120)history.removeFirst();}
            var stack=mc.player.getInventory().getItem(m.slot());var cfg=DM300Item.data(stack);
            if(stack.getItem() instanceof DM300Item&&DM300Item.mode(stack)==DM300Mode.CONT&&latest.getDouble("raw")<DM300Item.continuity(cfg)&&System.nanoTime()-beep>220_000_000L){
                beep=System.nanoTime();mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP,1.8f,.35f));
            }
        }
    }
    static void open(int slot){var mc=Minecraft.getInstance();if(mc.player!=null&&mc.player.getInventory().getItem(slot).getItem() instanceof DM300Item)mc.setScreen(new DM300Screen(slot));}
    static CompoundTag reading(int s,CompoundTag settings){
        var mc=Minecraft.getInstance();if(mc.level!=world||slot!=s||System.nanoTime()-received>1_500_000_000L)return new CompoundTag();
        if(settings.hasUUID("instrument")&&latest.hasUUID("instrument")&&!settings.getUUID("instrument").equals(latest.getUUID("instrument")))return new CompoundTag();
        boolean hold=settings.getBoolean("hold");
        if(!latest.getBoolean("valid")){frozen=new CompoundTag();holding=false;return latest;}
        if(hold&&!holding)frozen=latest.copy();holding=hold;
        return hold?frozen:latest;
    }
    static List<Double> history(int s){return s==slot&&Minecraft.getInstance().level==world&&System.nanoTime()-received<=1_500_000_000L?List.copyOf(history):List.of();}
    static String display(CompoundTag r,DM300Mode mode,CompoundTag cfg){
        if(mode==DM300Mode.OFF)return "OFF";
        if(!r.getString("mode").equals(mode.name()))return "---";
        if(!r.getBoolean("valid"))return switch(r.getString("status")){case "OL","FUSE","LIVE","DISCONNECTED"->r.getString("status");default->"---";};
        double v=r.getDouble("value"),raw=r.getDouble("raw");
        if(cfg.getBoolean("manual")&&Math.abs(raw)>DM300Item.manualRange(cfg,mode))return "OL";
        double a=Math.abs(v);String prefix="",unit=mode.unit;
        if(!unit.isEmpty()){
            if(a>=1e6){v/=1e6;prefix="M";}else if(a>=1e3){v/=1e3;prefix="k";}else if(a>0&&a<.001){v*=1e6;prefix="u";}else if(a>0&&a<1){v*=1e3;prefix="m";}
        }
        return String.format(Locale.ROOT,"%.5g%s",v,unit.isEmpty()?"":" "+prefix+unit);
    }
    @SubscribeEvent public static void keys(net.minecraftforge.event.TickEvent.ClientTickEvent e){
        if(e.phase!=net.minecraftforge.event.TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        while(DM300Keys.HELP.consumeClick()){
            if(mc.player==null)continue;
            if(mc.screen instanceof DM300HelpScreen help){help.onClose();continue;}
            if(mc.screen instanceof DM300Screen||mc.player.getMainHandItem().getItem() instanceof DM300Item||mc.player.getOffhandItem().getItem() instanceof DM300Item)mc.setScreen(new DM300HelpScreen(mc.screen));
        }
    }
    @SubscribeEvent public static void inventory(ScreenEvent.MouseButtonPressed.Pre e){
        if(e.getButton()!=1||!(e.getScreen() instanceof InventoryScreen screen))return;
        var mc=Minecraft.getInstance();var s=screen.getSlotUnderMouse();
        if(mc.player!=null&&s!=null&&s.container==mc.player.getInventory()&&screen.getMenu().getCarried().isEmpty()&&s.getItem().getItem() instanceof DM300Item){
            e.setCanceled(true);open(s.getContainerSlot());
        }
    }
    static int hudPosition(CompoundTag cfg){return cfg.contains("hudPos")?Math.max(0,Math.min(3,cfg.getInt("hudPos"))):3;}
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.options.hideGui||mc.screen!=null)return;
        int s=mc.player.getInventory().selected;var stack=mc.player.getMainHandItem();
        if(!(stack.getItem() instanceof DM300Item)){s=40;stack=mc.player.getOffhandItem();}
        if(!(stack.getItem() instanceof DM300Item))return;
        var cfg=DM300Item.data(stack);if(cfg.getBoolean("hudOff"))return;
        var mode=DM300Item.mode(stack);var r=reading(s,cfg);GuiGraphics g=e.getGuiGraphics();
        float scale=.75f+Math.max(0,Math.min(2,cfg.getInt("hudSize")))*.25f;
        int position=hudPosition(cfg),sw=mc.getWindow().getGuiScaledWidth(),sh=mc.getWindow().getGuiScaledHeight();
        int left=position==1||position==3?8:sw-(int)(138*scale)-8;
        int top=position>=2?20:sh-(int)(80*scale)-25;
        g.pose().pushPose();g.pose().translate(left,top,0);g.pose().scale(scale,scale,1);
        int x=0,y=0;
        g.fill(x,y,x+138,y+80,0xffd6a52d);g.fill(x+4,y+4,x+134,y+76,0xff242b30);
        g.drawString(mc.font,"IED  DM-300",x+10,y+9,0xffebedef,false);
        g.drawString(mc.font,mode.label,x+10,y+21,0xffefca65,false);
        g.fill(x+9,y+32,x+129,y+56,cfg.getBoolean("backlightOff")?0xff899a78:0xffbbd1a5);
        var value=display(r,mode,cfg);g.drawString(mc.font,value,x+124-mc.font.width(value),y+40,0xff26362a,false);
        String state=cfg.getBoolean("hold")?"HOLD":r.getString("status");
        if(state.isEmpty())state="CONNECT";
        if(cfg.getBoolean("hold")&&!r.getBoolean("valid"))state=r.getString("status").isEmpty()?"CONNECT":r.getString("status");
        g.drawString(mc.font,mc.font.plainSubstrByWidth(state,120),x+10,y+62,0xffd0d8d8,false);
        var help=Component.translatable("ied.dm300.hud.help",DM300Keys.HELP.getTranslatedKeyMessage());
        g.drawString(mc.font,help,x+10,y-12,0xffe9d18d,true);
        g.pose().popPose();
    }
}
