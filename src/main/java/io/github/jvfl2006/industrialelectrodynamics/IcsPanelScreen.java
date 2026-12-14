package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus;
import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Server-driven monitor; its graph uses measured samples, never random client animation. */
final class IcsPanelScreen extends Screen {
    private final BlockPos pos;
    private CompoundTag data;
    private int x, y, age, ticks;
    private EditBox xField, yField, zField, signalField;
    private Button link, unlink, emergency;
    private boolean tripConfirmation;
    private static final int W=390, H=260;

    private IcsPanelScreen(BlockPos pos, CompoundTag data) {
        super(Component.translatable("ied.ics.title"));
        this.pos=pos;
        this.data=data;
    }
    static void receive(LabNetwork.Panel packet) {
        var minecraft=Minecraft.getInstance();
        if (packet.open()) minecraft.setScreen(new IcsPanelScreen(packet.pos(),packet.data()));
        else if (minecraft.screen instanceof IcsPanelScreen screen
                 && screen.pos.equals(packet.pos()) && packet.data().hasUUID("token")
                 && screen.data.hasUUID("token")
                 && screen.data.getUUID("token").equals(packet.data().getUUID("token"))) {
            screen.data=packet.data();
            screen.age=0;
            screen.updateButtons();
        }
    }
    private static Component tr(String key) { return Component.translatable("ied.ics."+key); }
    private EditBox edit(int atX, int atY, int width, String initial, int max) {
        var input=new EditBox(font, atX, atY, width, 18, Component.empty());
        input.setMaxLength(max);
        input.setValue(initial);
        return addRenderableWidget(input);
    }
    @Override protected void init() {
        x=(width-W)/2;
        y=(height-H)/2;
        clearWidgets();
        xField=edit(x+19,y+207,52, data.getBoolean("linked")?Integer.toString(data.getInt("x")):"",11);
        yField=edit(x+77,y+207,52, data.getBoolean("linked")?Integer.toString(data.getInt("y")):"",11);
        zField=edit(x+135,y+207,52,data.getBoolean("linked")?Integer.toString(data.getInt("z")):"",11);
        signalField=edit(x+194,y+207,98,data.getString("metric"),48);
        link=addRenderableWidget(Button.builder(tr("link"),button->link()).bounds(x+299,y+207,74,18).build());
        unlink=addRenderableWidget(Button.builder(tr("unlink"),button->unlink()).bounds(x+19,y+233,100,18).build());
        emergency=addRenderableWidget(Button.builder(tr("emergency_trip"),button->emergencyTrip()).bounds(x+128,y+233,161,18).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),button->onClose())
                .bounds(x+299,y+233,74,18).build());
        updateButtons();
    }
    private void updateButtons() {
        boolean allowed=age<=100&&data.getBoolean("editable");
        if(link!=null)link.active=allowed;
        if(unlink!=null)unlink.active=allowed&&data.getBoolean("linked");
        if(emergency!=null) {
            emergency.visible="monitor".equals(data.getString("device"))&&data.getBoolean("icsCommandAuthorized");
            emergency.active=allowed&&data.getBoolean("linked")&&data.getBoolean("icsCommandAuthorized");
        }
        if(xField!=null)xField.setEditable(allowed);
        if(yField!=null)yField.setEditable(allowed);
        if(zField!=null)zField.setEditable(allowed);
        if(signalField!=null)signalField.setEditable(allowed);
    }
    private void link() {
        tripConfirmation=false;
        if(emergency!=null)emergency.setMessage(tr("emergency_trip"));
        try {
            CompoundTag command=new CompoundTag();
            command.putUUID("token",data.getUUID("token"));
            command.putString("action","link");
            command.putInt("x",Integer.parseInt(xField.getValue()));
            command.putInt("y",Integer.parseInt(yField.getValue()));
            command.putInt("z",Integer.parseInt(zField.getValue()));
            command.putString("metric",signalField.getValue().trim());
            LabNetwork.request(pos,true,command);
        } catch(NumberFormatException ignored) {}
    }
    private void emergencyTrip() {
        if(!tripConfirmation) {
            tripConfirmation=true;
            emergency.setMessage(tr("confirm_trip"));
            return;
        }
        tripConfirmation=false;
        emergency.setMessage(tr("emergency_trip"));
        var command=new CompoundTag();
        command.putUUID("token",data.getUUID("token"));
        command.putString("action","trip");
        command.putBoolean("confirmed",true);
        LabNetwork.request(pos,true,command);
    }
    private void unlink() {
        tripConfirmation=false;
        if(emergency!=null)emergency.setMessage(tr("emergency_trip"));
        CompoundTag command=new CompoundTag();
        command.putUUID("token",data.getUUID("token"));
        command.putString("action","unlink");
        LabNetwork.request(pos,true,command);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick() {
        super.tick();
        age++;
        if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());
        if(age==101)updateButtons();
    }
    private void text(GuiGraphics g,String text,int dx,int dy,int max,int color) {
        g.drawString(font,font.plainSubstrByWidth(text,max),x+dx,y+dy,color,false);
    }
    private static String value(double number) {
        if(!Double.isFinite(number))return "n/a";
        return String.format(Locale.ROOT,"%.4g",number);
    }
    private void history(GuiGraphics g, int left,int top,int right,int bottom) {
        g.fill(left,top,right,bottom,0xff18232c);
        for(int i=1;i<4;i++) {
            int yy=top+(bottom-top)*i/4;
            g.fill(left+1,yy,right-1,yy+1,0xff31414a);
        }
        var list=data.getList("history",10);
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(int i=0;i<list.size();i++) {
            var row=list.getCompound(i);
            if(row.getBoolean("valid")) {
                min=Math.min(min,row.getDouble("value"));
                max=Math.max(max,row.getDouble("value"));
            }
        }
        if(!Double.isFinite(min)||!Double.isFinite(max)) {
            text(g,tr("no_history").getString(),left-x+6,top-y+8,right-left-12,0xffa7bac2);
            return;
        }
        // Flat data is drawn in the center; there is never a fake full-scale deflection.
        double span=max-min;
        int prevX=-1,prevY=-1;
        for(int i=0;i<list.size();i++) {
            var row=list.getCompound(i);
            if(!row.getBoolean("valid")) {prevX=-1;continue;}
            int px=left+5+(right-left-11)*i/Math.max(1,list.size()-1);
            int py=span==0?(top+bottom)/2:bottom-6-(int)Math.round((row.getDouble("value")-min)/span*(bottom-top-12));
            if(prevX>=0) {
                int steps=Math.max(1,Math.abs(px-prevX));
                for(int step=0;step<=steps;step++) {
                    int xi=prevX+(px-prevX)*step/steps;
                    int yi=prevY+(py-prevY)*step/steps;
                    g.fill(xi,yi,xi+2,yi+2,0xff91d3e8);
                }
            }
            g.fill(px-1,py-1,px+2,py+2,0xffc2edfa);
            prevX=px;prevY=py;
        }
        text(g,"min "+value(min),left-x+5,top-y+5,95,0xffb6c5c9);
        text(g,"max "+value(max),right-x-98,top-y+5,95,0xffb6c5c9);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        renderBackground(g);
        g.fill(x-2,y-2,x+W+2,y+H+2,0xff65747b);
        g.fill(x,y,x+W,y+H,0xff243039);
        g.fill(x,y+31,x+W,y+33,0xff70bccf);
        text(g,title.getString(),13,12,W-26,0xffe5edf0);
        String quality=age>100?"STALE":data.getString("quality");
        int qualityColor=quality.equals("GOOD")?0xffa8e7bf:quality.equals("STALE")?0xfff4cd88:0xffef9e97;
        text(g,quality,307,13,70,qualityColor);
        text(g,tr("address").getString()+": "+(data.getBoolean("linked")?
                data.getInt("x")+", "+data.getInt("y")+", "+data.getInt("z"):
                tr("unlinked").getString()),19,42,330,0xffb4c8d0);
        text(g,data.getString("metric"),19,60,170,0xff8ed5ed);
        if(data.getBoolean("hasValue")) {
            String formatted=value(data.getDouble("value"))+" "+data.getString("unit");
            text(g,formatted,19,77,340,0xfff0f4f5);
        } else text(g,tr("no_signal").getString(),19,77,340,0xfff2c3a0);
        if(data.getBoolean("highAlarm")||data.getBoolean("lowAlarm")) {
            g.fill(x+275,y+57,x+372,y+83,0xff8a3339);
            text(g,tr("alarm").getString(),285,66,80,0xffffe0d9);
        }
        history(g,x+19,y+101,x+372,y+190);
        text(g,tr("target").getString()+"  X        Y        Z         "+tr("signal").getString(),
                19,195,353,0xffc1d0d7);
        text(g,tr("read_only").getString(),130,238,160,0xff9aadb5);
        super.render(g,mouseX,mouseY,partialTick);
    }
}
