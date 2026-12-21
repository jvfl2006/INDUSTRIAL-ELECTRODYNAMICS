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
    private Button link, unlink, emergency, rbmkView, accessView;
    private boolean tripConfirmation;
    private boolean alarmTab;
    private boolean archiveTab;
    private Button archiveToggle;
    private boolean highEnabled, lowEnabled;
    private EditBox highThreshold,highHysteresis,lowThreshold,lowHysteresis;
    private Button highToggle,lowToggle,highApply,lowApply,ackHigh,ackLow,networkMode,radioApply,operatorTab,redstoneButton;
    private EditBox radioField;
    private static final int W=390, H=286;

    IcsPanelScreen(BlockPos pos, CompoundTag data) {
        super(Component.translatable("ied.ics.title"));
        this.pos=pos;
        this.data=data;
    }
    static void receive(LabNetwork.Panel packet) {
        var minecraft=Minecraft.getInstance();
        if (packet.open())
            minecraft.setScreen("ror_multi".equals(packet.data().getString("device"))?new RorMultiPanelScreen(packet.pos(),packet.data()):"matrix".equals(packet.data().getString("device"))
                    ?new IcsMatrixScreen(packet.pos(),packet.data())
                    :new IcsPanelScreen(packet.pos(),packet.data()));
        else if (minecraft.screen instanceof RorMultiPanelScreen) RorMultiPanelScreen.receive(packet);
        else if (minecraft.screen instanceof IcsMatrixScreen) IcsMatrixScreen.receive(packet);
        else if (minecraft.screen instanceof IcsRbmkScreen) IcsRbmkScreen.receive(packet);
        else if (minecraft.screen instanceof IcsAccessScreen) IcsAccessScreen.receive(packet);
        else if (minecraft.screen instanceof IcsOperatorScreen) IcsOperatorScreen.receive(packet);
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
        link=unlink=emergency=rbmkView=accessView=archiveToggle=null;
        radioApply=operatorTab=null;
        xField=yField=zField=signalField=radioField=null;
        addRenderableWidget(Button.builder(tr("overview_tab"),b->{alarmTab=false;init();})
                .bounds(x+179,y+8,63,18).build()).active=alarmTab;
        addRenderableWidget(Button.builder(tr("alarms_tab"),b->{alarmTab=true;init();})
                .bounds(x+247,y+8,60,18).build()).active=!alarmTab;
        operatorTab=addRenderableWidget(Button.builder(tr("operator_tab"),b->
                Minecraft.getInstance().setScreen(new IcsOperatorScreen(pos,data)))
                .bounds(x+311,y+8,65,18).build());
        highToggle=lowToggle=highApply=lowApply=ackHigh=ackLow=networkMode=redstoneButton=null;
        highThreshold=highHysteresis=lowThreshold=lowHysteresis=null;
        if(alarmTab){
            highEnabled=data.getBoolean("highEnabled");
            lowEnabled=data.getBoolean("lowEnabled");
            highToggle=addRenderableWidget(Button.builder(alarmLabel("high",highEnabled),
                    b->{highEnabled=!highEnabled;b.setMessage(alarmLabel("high",highEnabled));})
                    .bounds(x+19,y+76,88,18).build());
            highThreshold=edit(x+117,y+76,88,Double.toString(data.getDouble("highThreshold")),15);
            highHysteresis=edit(x+213,y+76,70,Double.toString(data.getDouble("highHysteresis")),15);
            highApply=addRenderableWidget(Button.builder(tr("apply_alarm"),
                    b->applyAlarm("High",highEnabled,highThreshold,highHysteresis))
                    .bounds(x+292,y+76,80,18).build());
            lowToggle=addRenderableWidget(Button.builder(alarmLabel("low",lowEnabled),
                    b->{lowEnabled=!lowEnabled;b.setMessage(alarmLabel("low",lowEnabled));})
                    .bounds(x+19,y+159,88,18).build());
            lowThreshold=edit(x+117,y+159,88,Double.toString(data.getDouble("lowThreshold")),15);
            lowHysteresis=edit(x+213,y+159,70,Double.toString(data.getDouble("lowHysteresis")),15);
            lowApply=addRenderableWidget(Button.builder(tr("apply_alarm"),
                    b->applyAlarm("Low",lowEnabled,lowThreshold,lowHysteresis))
                    .bounds(x+292,y+159,80,18).build());
            ackHigh=addRenderableWidget(Button.builder(tr("ack_alarm"),b->ackAlarm("High"))
                    .bounds(x+267,y+106,105,17).build());
            ackLow=addRenderableWidget(Button.builder(tr("ack_alarm"),b->ackAlarm("Low"))
                    .bounds(x+267,y+189,105,17).build());
            if(!"radio".equals(data.getString("device"))
                    &&!"matrix".equals(data.getString("device")))
                redstoneButton=addRenderableWidget(Button.builder(redstoneLabel(),b->toggleRedstone())
                        .bounds(x+19,y+229,266,18).build());
            if(!"radio".equals(data.getString("device")))
                networkMode=addRenderableWidget(Button.builder(networkLabel(),b->toggleNetwork())
                        .bounds(x+19,y+260,268,18).build());
            addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose())
                    .bounds(x+299,y+260,74,18).build());
            updateButtons();
            return;
        }
        if("radio".equals(data.getString("device"))){
            radioField=edit(x+19,y+207,260,data.getString("radioChannel"),48);
            radioApply=addRenderableWidget(Button.builder(tr("radio_apply"),b->applyRadio())
                    .bounds(x+285,y+207,88,18).build());
            addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose())
                    .bounds(x+299,y+233,74,18).build());
            updateButtons();
            return;
        }
        archiveToggle=addRenderableWidget(Button.builder(archiveLabel(),b->{
                archiveTab=!archiveTab;
                b.setMessage(archiveLabel());
            }).bounds(x+19,y+87,121,13).build());
        xField=edit(x+19,y+207,52, data.getBoolean("linked")?Integer.toString(data.getInt("x")):"",11);
        yField=edit(x+77,y+207,52, data.getBoolean("linked")?Integer.toString(data.getInt("y")):"",11);
        zField=edit(x+135,y+207,52,data.getBoolean("linked")?Integer.toString(data.getInt("z")):"",11);
        signalField=edit(x+194,y+207,98,data.getString("metric"),48);
        link=addRenderableWidget(Button.builder(tr("link"),button->link()).bounds(x+299,y+207,74,18).build());
        unlink=addRenderableWidget(Button.builder(tr("unlink"),button->unlink()).bounds(x+19,y+233,100,18).build());
        emergency=addRenderableWidget(Button.builder(tr("emergency_trip"),button->emergencyTrip()).bounds(x+128,y+233,161,18).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),button->onClose())
                .bounds(x+299,y+233,74,18).build());
        rbmkView=addRenderableWidget(Button.builder(tr("rbmk_open"),b->
                Minecraft.getInstance().setScreen(new IcsRbmkScreen(pos,data)))
                .bounds(x+19,y+259,173,20).build());
        accessView=addRenderableWidget(Button.builder(tr("access_open"),b->
                Minecraft.getInstance().setScreen(new IcsAccessScreen(pos,data)))
                .bounds(x+199,y+259,173,20).build());
        updateButtons();
    }
    private void updateButtons() {
        boolean allowed=age<=100&&data.getBoolean("editable");
        if(operatorTab!=null)operatorTab.active="monitor".equals(data.getString("device"))
                &&data.getBoolean("icsCommandAuthorized");
        if(radioApply!=null)radioApply.active=allowed;
        if(radioField!=null)radioField.setEditable(allowed);
        if(accessView!=null)accessView.active=age<=100;
        if(archiveToggle!=null)archiveToggle.active=age<=100&&data.getList("archive",10).size()>1;
        if(rbmkView!=null){rbmkView.visible="monitor".equals(data.getString("device"))&&data.getBoolean("rbmkAvailable");
            rbmkView.active=age<=100&&data.getCompound("rbmk").getBoolean("available");}
        if(link!=null)link.active=allowed;
        if(unlink!=null)unlink.active=allowed&&data.getBoolean("linked");
        if(emergency!=null) {
            emergency.visible=("monitor".equals(data.getString("device"))||"button".equals(data.getString("device")))&&data.getBoolean("icsCommandAuthorized");
            emergency.active=allowed&&data.getBoolean("linked")&&data.getBoolean("icsCommandAuthorized");
        }
        if(redstoneButton!=null){
            redstoneButton.active=allowed;
            redstoneButton.setMessage(redstoneLabel());
        }
        if(networkMode!=null){
            networkMode.active=allowed;
            networkMode.setMessage(networkLabel());
        }
        if(highApply!=null)highApply.active=allowed;
        if(lowApply!=null)lowApply.active=allowed;
        if(highToggle!=null)highToggle.active=allowed;
        if(lowToggle!=null)lowToggle.active=allowed;
        if(ackHigh!=null)ackHigh.active=allowed&&data.getBoolean("highActive")
                &&!data.getBoolean("highAcknowledged");
        if(ackLow!=null)ackLow.active=allowed&&data.getBoolean("lowActive")
                &&!data.getBoolean("lowAcknowledged");
        if(highThreshold!=null)highThreshold.setEditable(allowed);
        if(highHysteresis!=null)highHysteresis.setEditable(allowed);
        if(lowThreshold!=null)lowThreshold.setEditable(allowed);
        if(lowHysteresis!=null)lowHysteresis.setEditable(allowed);
        if(xField!=null)xField.setEditable(allowed);
        if(yField!=null)yField.setEditable(allowed);
        if(zField!=null)zField.setEditable(allowed);
        if(signalField!=null)signalField.setEditable(allowed);
    }
    private Component redstoneLabel(){
        return tr(data.getBoolean("redstoneEnabled")?"redstone_on":"redstone_off");
    }
    private void toggleRedstone(){
        if(!data.getBoolean("editable"))return;
        var req=new CompoundTag();
        req.putUUID("token",data.getUUID("token"));
        req.putString("action","redstoneOutput");
        req.putBoolean("enabled",!data.getBoolean("redstoneEnabled"));
        LabNetwork.request(pos,true,req);
    }
    private Component networkLabel(){
        return tr(data.getBoolean("wiredMode")?"wired_enabled":"wired_disabled");
    }
    private void toggleNetwork(){
        if(!data.getBoolean("editable"))return;
        var req=new CompoundTag();
        req.putUUID("token",data.getUUID("token"));
        req.putString("action","networkMode");
        req.putBoolean("wired",!data.getBoolean("wiredMode"));
        LabNetwork.request(pos,true,req);
    }
    private void applyRadio(){
        if(!data.getBoolean("editable")||radioField==null)return;
        var req=new CompoundTag();
        req.putUUID("token",data.getUUID("token"));
        req.putString("action","radioChannel");
        req.putString("channel",radioField.getValue().trim());
        LabNetwork.request(pos,true,req);
    }
    private Component archiveLabel(){
        return tr(archiveTab?"live_toggle":"archive_toggle");
    }
    private static Component alarmLabel(String name,boolean enabled){
        return Component.literal(name.toUpperCase(Locale.ROOT)+" "+(enabled?"ON":"OFF"));
    }
    private void ackAlarm(String direction){
        if(!data.getBoolean("editable"))return;
        var req=new CompoundTag();
        req.putUUID("token",data.getUUID("token"));
        req.putString("action","ack"+direction);
        LabNetwork.request(pos,true,req);
    }
    private void applyAlarm(String direction,boolean enabled,EditBox threshold,EditBox hysteresis){
        if(!data.getBoolean("editable"))return;
        try{
            var req=new CompoundTag();
            req.putUUID("token",data.getUUID("token"));
            req.putString("action","alarm"+direction);
            req.putBoolean("enabled",enabled);
            req.putDouble("threshold",Double.parseDouble(threshold.getValue().replace(',','.')));
            req.putDouble("hysteresis",Double.parseDouble(hysteresis.getValue().replace(',','.')));
            LabNetwork.request(pos,true,req);
        }catch(NumberFormatException e){}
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
        command.putLong("expectedTarget",new BlockPos(data.getInt("x"),data.getInt("y"),data.getInt("z")).asLong());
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
        var list=data.getList(archiveTab?"archive":"history",10);
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(int i=0;i<list.size();i++) {
            var row=list.getCompound(i);
            if((archiveTab||row.getBoolean("valid"))&&Double.isFinite(row.getDouble("value"))) {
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
            if(!archiveTab&&!row.getBoolean("valid")) {prevX=-1;continue;}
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
        text(g,title.getString(),13,12,162,0xffe5edf0);
        String quality=age>100?"STALE":data.getString("quality");
        int qualityColor=quality.equals("GOOD")?0xffa8e7bf:quality.equals("STALE")?0xfff4cd88:0xffef9e97;
        text(g,quality,307,75,70,qualityColor);
        if(alarmTab){
            g.fill(x+12,y+50,x+W-12,y+132,0xff172931);
            g.fill(x+12,y+135,x+W-12,y+216,0xff172931);
            text(g,tr("high_rule").getString(),19,53,240,0xffdcebef);
            text(g,tr("low_rule").getString(),19,138,240,0xffdcebef);
            text(g,tr("threshold").getString(),117,65,91,0xff9fb8c3);
            text(g,tr("hysteresis").getString(),213,65,75,0xff9fb8c3);
            text(g,tr("threshold").getString(),117,148,91,0xff9fb8c3);
            text(g,tr("hysteresis").getString(),213,148,75,0xff9fb8c3);
            text(g,tr("state").getString()+": "+(data.getBoolean("highActive")?tr("active").getString():tr("normal").getString())
                    +" / "+(data.getBoolean("highAcknowledged")?tr("acknowledged").getString():""),19,111,238,
                    data.getBoolean("highActive")?0xffff9999:0xff9bd7b2);
            text(g,tr("state").getString()+": "+(data.getBoolean("lowActive")?tr("active").getString():tr("normal").getString())
                    +" / "+(data.getBoolean("lowAcknowledged")?tr("acknowledged").getString():""),19,194,238,
                    data.getBoolean("lowActive")?0xffff9999:0xff9bd7b2);
            text(g,tr("read_only").getString(),292,244,80,0xff9aadb5);
            super.render(g,mouseX,mouseY,partialTick);
            return;
        }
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
        text(g,tr("bus_status").getString()+": "+data.getString("routeStatus"),
                220,89,147,data.getString("routeStatus").equals("CONNECTED")?0xff9cddb2:0xfff3c789);
        history(g,x+19,y+101,x+372,y+190);
        if("radio".equals(data.getString("device")))
            text(g,tr("radio_channel").getString(),19,195,353,0xffc1d0d7);
        else
            text(g,tr("target").getString()+"  X        Y        Z         "+tr("signal").getString(),
                    19,195,353,0xffc1d0d7);
        text(g,tr("read_only").getString(),130,238,160,0xff9aadb5);
        super.render(g,mouseX,mouseY,partialTick);
    }
}
