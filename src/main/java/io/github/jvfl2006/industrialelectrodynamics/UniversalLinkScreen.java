package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

final class UniversalLinkScreen extends Screen {
    private final InteractionHand hand;
    private final List<String> channels=new ArrayList<>(),metrics=new ArrayList<>();
    private String source="",coords="",selected="";
    private int metricIndex,channelIndex;
    private EditBox name;
    private Button metricButton,channelButton,assignButton,selectButton,removeButton;
    private UniversalLinkScreen(InteractionHand hand,CompoundTag data){
        super(Component.translatable("ied.link.title"));this.hand=hand;load(data);
    }
    static void receive(UniversalLinkNetwork.Snapshot packet){
        var mc=Minecraft.getInstance();
        if(mc.player==null||!(mc.player.getItemInHand(packet.hand()).getItem() instanceof UniversalLinkItem))return;
        if(mc.screen instanceof UniversalLinkScreen screen&&screen.hand==packet.hand()){
            String entered=screen.name==null?"":screen.name.getValue();screen.load(packet.data());screen.clearWidgets();screen.init();
            if(screen.name!=null&&!entered.isEmpty())screen.name.setValue(entered);
        }else if(packet.open())mc.setScreen(new UniversalLinkScreen(packet.hand(),packet.data()));
    }
    private void load(CompoundTag data){
        if(data==null)return;
        String prior=metrics.isEmpty()?"":metrics.get(Math.min(metricIndex,metrics.size()-1));
        channels.clear();metrics.clear();
        for(var raw:data.getList("channels",Tag.TAG_COMPOUND)){
            if(raw instanceof CompoundTag row&&channels.size()<32)channels.add(row.getString("name"));
        }
        var list=data.getList("metrics",Tag.TAG_STRING);
        for(int i=0;i<Math.min(96,list.size());i++)metrics.add(list.getString(i));
        source=data.getString("source");coords=data.getString("coords");selected=data.getString("selected");
        channelIndex=Math.max(0,channels.indexOf(selected));metricIndex=Math.max(0,metrics.indexOf(prior));
    }
    private String channel(){return channels.isEmpty()?"":channels.get(channelIndex);}
    private String metric(){return metrics.isEmpty()?"":metrics.get(metricIndex);}
    private Component tr(String key){return Component.translatable("ied.link."+key);}
    private int left(){return (width-320)/2;} private int top(){return (height-210)/2;}
    @Override protected void init(){
        int x=left(),y=top();
        metricButton=addRenderableWidget(Button.builder(Component.literal(metric().isEmpty()?"—":metric()),b->{
            if(!metrics.isEmpty()){metricIndex=(metricIndex+1)%metrics.size();b.setMessage(Component.literal(metric()));}
        }).bounds(x+96,y+54,210,20).build());
        metricButton.active=!metrics.isEmpty();
        name=new EditBox(font,x+96,y+82,210,20,tr("channel"));name.setMaxLength(32);name.setValue(selected);addRenderableWidget(name);
        assignButton=addRenderableWidget(Button.builder(tr("assign"),b->{
            String value=name.getValue().trim();if(value.matches("[A-Za-z0-9_.-]{1,32}")&&!metric().isEmpty())
                UniversalLinkNetwork.request(hand,UniversalLinkNetwork.ASSIGN,value,metric());
        }).bounds(x+14,y+109,292,20).build());assignButton.active=!metrics.isEmpty();
        channelButton=addRenderableWidget(Button.builder(Component.literal(channel().isEmpty()?"—":channel()),b->{
            if(!channels.isEmpty()){channelIndex=(channelIndex+1)%channels.size();b.setMessage(Component.literal(channel()));}
        }).bounds(x+14,y+146,158,20).build());channelButton.active=!channels.isEmpty();
        selectButton=addRenderableWidget(Button.builder(tr("select"),b->UniversalLinkNetwork.request(hand,UniversalLinkNetwork.SELECT,channel(),"")).bounds(x+177,y+146,77,20).build());
        removeButton=addRenderableWidget(Button.builder(tr("remove"),b->UniversalLinkNetwork.request(hand,UniversalLinkNetwork.REMOVE,channel(),"")).bounds(x+259,y+146,47,20).build());
        selectButton.active=removeButton.active=!channels.isEmpty();
        addRenderableWidget(Button.builder(tr("refresh"),b->UniversalLinkNetwork.request(hand,UniversalLinkNetwork.REFRESH,"","")).bounds(x+14,y+176,292,20).build());
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(minecraft==null||minecraft.player==null||!(minecraft.player.getItemInHand(hand).getItem() instanceof UniversalLinkItem))onClose();}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g);int x=left(),y=top();
        g.fill(x,y,x+320,y+210,0xff14212b);g.fill(x,y,x+320,y+3,0xff39c4b2);
        g.drawString(font,title,x+14,y+10,0xffe2eff4,false);
        String src=source.isEmpty()?tr("no_source").getString():source+" @ "+coords;
        g.drawString(font,font.plainSubstrByWidth(src,292),x+14,y+30,0xffaac7d1,false);
        g.drawString(font,tr("metric"),x+14,y+60,0xffb5d3de,false);
        g.drawString(font,tr("channel"),x+14,y+88,0xffb5d3de,false);
        g.drawString(font,tr("selected").getString()+": "+selected,x+14,y+133,0xff70d9c6,false);
        super.render(g,mouseX,mouseY,partial);
    }
}
