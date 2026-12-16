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

/**
 * Live, scrollable channel console with independent states. All mutations and
 * the displayed ON/OFF flags come from the authoritative server.
 */
final class PortableRadioScreen extends Screen {
    private static final int WIDTH=360,ROW_STEP=35;
    private record Channel(String name,boolean on){}
    private final InteractionHand hand;
    private final ArrayList<Channel> channels=new ArrayList<>();
    private String selected="",dimension="";
    private boolean hbm;
    private int capacity=PortableRadioChannelBook.MAX_ON_REMOTE;
    private int scroll;
    private int refreshTicks;
    private EditBox addBox;

    private PortableRadioScreen(InteractionHand hand,CompoundTag data){
        super(Component.translatable("ied.portable_radio.panel.title"));
        this.hand=hand;
        load(data);
    }

    private void load(CompoundTag data){
        channels.clear();
        if(data!=null){
            var list=data.getList("channels",Tag.TAG_COMPOUND);
            for(int i=0;i<list.size()&&i<PortableRadioChannelBook.MAX_ON_REMOTE;i++){
                var item=list.getCompound(i);
                String name=item.getString("name");
                if(PortableRadioRules.valid(name))channels.add(new Channel(name,item.getBoolean("on")));
            }
            selected=data.getString("selected");
            dimension=data.getString("dimension");
            hbm=data.getBoolean("hbm");
            capacity=Math.max(1,Math.min(PortableRadioChannelBook.MAX_ON_REMOTE,data.getInt("capacity")));
        }
        scroll=Math.max(0,Math.min(scroll,Math.max(0,channels.size()-visibleRows())));
    }

    static void receive(PortableRadioNetwork.Snapshot packet){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||!(mc.player.getItemInHand(packet.hand()).getItem() instanceof PortableRadioItem))return;
        if(mc.screen instanceof PortableRadioScreen current&&current.hand==packet.hand()){
            current.applySnapshot(packet.data());
        }else if(packet.open()){
            mc.setScreen(new PortableRadioScreen(packet.hand(),packet.data()));
        }
    }

    private void applySnapshot(CompoundTag data){
        String before=signature();
        load(data);
        if(before.equals(signature()))return; // Do not interrupt active text entry.
        String typed=addBox==null?"":addBox.getValue();
        boolean focused=getFocused()==addBox;
        clearWidgets();
        init();
        if(addBox!=null){
            addBox.setValue(typed);
            if(focused)setInitialFocus(addBox);
        }
    }

    private String signature(){
        return channels.toString()+"|"+selected+"|"+dimension+"|"+hbm+"|"+capacity;
    }

    private int visibleRows(){return Math.max(2,Math.min(6,(height-150)/ROW_STEP));}\n    private int panelHeight(){return 135+visibleRows()*ROW_STEP;}\n    private int entryY(){return top()+69+visibleRows()*ROW_STEP+9;}\n    private int footerY(){return top()+69+visibleRows()*ROW_STEP+42;}\n    private int left(){return (width-WIDTH)/2;}
    private int top(){return (height-panelHeight())/2;}
    private int rowTop(int index){return top()+69+index*ROW_STEP;}

    @Override protected void init(){
        int x=left(),y=top();
        scroll=Math.max(0,Math.min(scroll,Math.max(0,channels.size()-visibleRows())));\n        for(int slot=0;slot<visibleRows();slot++){
            int idx=scroll+slot;
            if(idx>=channels.size())break;
            Channel row=channels.get(idx);
            int py=rowTop(slot), offset=idx;
            String clipped=font.plainSubstrByWidth(row.name(),166);
            String label=(row.name().equals(selected)?"* ":"")+"#"+(offset+1)+" "+clipped;
            addRenderableWidget(Button.builder(Component.literal(label),
                b->PortableRadioNetwork.request(hand,PortableRadioNetwork.SELECT,channels.get(offset).name()))
                .bounds(x+33,py+2,188,24).build());
            addRenderableWidget(Button.builder(Component.translatable(
                row.on()?"ied.portable_radio.row.on":"ied.portable_radio.row.off"),
                b->PortableRadioNetwork.request(hand,channels.get(offset).on()
                    ?PortableRadioNetwork.OFF:PortableRadioNetwork.ON,channels.get(offset).name()))
                .bounds(x+230,py+2,77,24).build());
            addRenderableWidget(Button.builder(Component.literal("X"),
                b->PortableRadioNetwork.request(hand,PortableRadioNetwork.REMOVE,channels.get(offset).name()))
                .bounds(x+315,py+2,28,24).build());
        }
        addRenderableWidget(Button.builder(Component.literal("<"),
            b->scrollBy(-1)).bounds(x+272,y+39,30,20).build()).active=scroll>0;
        addRenderableWidget(Button.builder(Component.literal(">"),
            b->scrollBy(1)).bounds(x+309,y+39,34,20).build()).active=scroll+visibleRows()<channels.size();

        addBox=new EditBox(font,x+16,entryY(),242,20,
            Component.translatable("ied.portable_radio.panel.add_hint"));
        addBox.setMaxLength(48);
        addBox.setHint(Component.translatable("ied.portable_radio.panel.add_hint"));
        addRenderableWidget(addBox);
        addRenderableWidget(Button.builder(Component.translatable("ied.portable_radio.panel.add"),
            b->addChannel()).bounds(x+264,entryY(),79,20).build()).active=channels.size()<capacity;
    }

    private void addChannel(){
        String channel=PortableRadioRules.normalize(addBox.getValue());
        if(!PortableRadioRules.valid(channel)){
            addBox.setTextColor(0xffff7777);
            return;
        }
        if(channels.stream().anyMatch(c->c.name().equals(channel))){
            addBox.setTextColor(0xffffb267);
            return;
        }
        addBox.setTextColor(0xffe6edf3);
        PortableRadioNetwork.request(hand,PortableRadioNetwork.ADD,channel);
        addBox.setValue("");
    }

    private void scrollBy(int amount){
        int next=Math.max(0,Math.min(Math.max(0,channels.size()-visibleRows()),scroll+amount));
        if(next!=scroll){
            scroll=next;
            String typed=addBox==null?"":addBox.getValue();
            clearWidgets();
            init();
            if(addBox!=null)addBox.setValue(typed);
        }
    }

    @Override public boolean mouseScrolled(double mouseX,double mouseY,double delta){
        if(mouseX>=left()&&mouseX<=left()+WIDTH&&mouseY>=top()+63&&mouseY<=top()+69+visibleRows()*ROW_STEP){
            scrollBy(delta>0?-1:1);
            return true;
        }
        return super.mouseScrolled(mouseX,mouseY,delta);
    }

    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers){
        if((keyCode==257||keyCode==335)&&getFocused()==addBox){
            addChannel();
            return true;
        }
        return super.keyPressed(keyCode,scanCode,modifiers);
    }

    @Override public void tick(){
        super.tick();
        if(minecraft==null||minecraft.player==null||
            !(minecraft.player.getItemInHand(hand).getItem() instanceof PortableRadioItem)){
            onClose();
            return;
        }
        if(++refreshTicks%40==0)PortableRadioNetwork.request(hand,PortableRadioNetwork.REFRESH,"");
    }

    @Override public boolean isPauseScreen(){return false;}

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g);
        int x=left(),y=top();
        // Industrial blacksteel console, illuminated teal rail, status contrasting colors.
        g.fill(x-2,y-2,x+WIDTH+2,y+panelHeight()+2,0xff101923);
        g.fillGradient(x,y,x+WIDTH,y+panelHeight(),0xff192834,0xff0e161e);
        g.fill(x,y,x+WIDTH,y+3,0xff33c9bf);
        g.fill(x+11,y+11,x+15,y+26,0xff45d5cd);
        g.drawString(font,title,x+22,y+12,0xffeaf5f7,false);
        g.drawString(font,"IED | HBM ROR",x+WIDTH-100,y+12,0xff86b6bf,false);

        int onCount=0;
        for(Channel row:channels)if(row.on())onCount++;
        g.drawString(font,Component.translatable("ied.portable_radio.panel.status",
            onCount,channels.size()),x+16,y+44,0xffc7dbe3,false);
        g.drawString(font,Component.literal((scroll+1)+"-"+Math.min(channels.size(),scroll+visibleRows())),
            x+235,y+44,0xff98aab8,false);

        for(int i=0;i<visibleRows();i++){
            int rowY=rowTop(i);
            int k=scroll+i;
            g.fill(x+11,rowY-2,x+349,rowY+30,i%2==0?0xff21303d:0xff1b2a36);
            if(k<channels.size()){
                Channel row=channels.get(k);
                int accent=row.on()?0xff48d5a2:0xff677789;
                g.fill(x+12,rowY+2,x+16,rowY+26,accent);
                if(row.name().equals(selected))g.fill(x+17,rowY+2,x+20,rowY+26,0xffd8b960);
                g.fill(x+23,rowY+10,x+28,rowY+15,accent);
            }
        }
        g.fill(x+11,entryY()-6,x+349,entryY()-5,0xff395566);
        g.drawString(font,Component.translatable("ied.portable_radio.panel.add_label"),x+16,entryY()-14,0xff97aab8,false);
        g.drawString(font,Component.translatable("ied.portable_radio.panel.footer",capacity),
            x+15,footerY(),0xff87a8b0,false);
        String env=hbm?"HBM: LINK":"HBM: OFF";
        g.drawString(font,env,x+WIDTH-72,footerY(),hbm?0xff60d9a9:0xffe9a16d,false);
        super.render(g,mouseX,mouseY,partial);
    }
}
