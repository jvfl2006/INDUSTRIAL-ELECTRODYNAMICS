package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * Remote Leviathan operator station. Each command needs a deliberate second
 * click; every actual action is re-authorized and interlocked by the server's
 * original turbine block entity. No client values ever become machine state
 * without going through Leviathan's own validation.
 */
final class IcsOperatorScreen extends Screen {
    private final BlockPos pos;
    private CompoundTag data;
    private EditBox rpm;
    private Button speed,stop,brake,relief;
    private int x,y,age,ticks;
    private String pending="";
    private double pendingRpm=Double.NaN;
    private static final int W=374,H=252;

    IcsOperatorScreen(BlockPos pos,CompoundTag data){
        super(Component.translatable("ied.ics.operator_title"));
        this.pos=pos;this.data=data;
    }
    static void receive(LabNetwork.Panel packet){
        var mc=Minecraft.getInstance();
        if(!(mc.screen instanceof IcsOperatorScreen screen)
                ||!screen.pos.equals(packet.pos())||packet.data()==null
                ||!packet.data().hasUUID("token")||!screen.data.hasUUID("token")
                ||!packet.data().getUUID("token").equals(screen.data.getUUID("token")))return;
        screen.data=packet.data();
        screen.age=0;
        screen.updateButtons();
    }
    private static Component tr(String name){return Component.translatable("ied.ics."+name);}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;
        clearWidgets();
        rpm=new EditBox(font,x+148,y+91,92,18,tr("target_rpm"));
        rpm.setMaxLength(14);
        if(data.getBoolean("controlTargetRpmValid"))
            rpm.setValue(String.format(Locale.ROOT,"%.2f",data.getDouble("controlTargetRpm")));
        addRenderableWidget(rpm);
        speed=addRenderableWidget(Button.builder(tr("remote_speed"),b->command("speed"))
                .bounds(x+248,y+91,113,18).build());
        stop=addRenderableWidget(Button.builder(tr("remote_stop"),b->command("stop"))
                .bounds(x+13,y+131,162,22).build());
        brake=addRenderableWidget(Button.builder(tr("remote_brake"),b->command("brake"))
                .bounds(x+191,y+131,170,22).build());
        relief=addRenderableWidget(Button.builder(tr("remote_relief"),b->command("relief"))
                .bounds(x+13,y+162,348,22).build());
        addRenderableWidget(Button.builder(tr("overview_tab"),b->
                Minecraft.getInstance().setScreen(new IcsPanelScreen(pos,data)))
                .bounds(x+13,y+221,104,19).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose())
                .bounds(x+280,y+221,81,19).build());
        updateButtons();
    }
    private boolean allowed(){
        return age<=100&&data.getBoolean("linked")&&data.getBoolean("editable")
                &&data.getBoolean("icsCommandAuthorized")
                &&"monitor".equals(data.getString("device"))
                &&(!data.getBoolean("wiredMode")||"CONNECTED".equals(data.getString("routeStatus")));
    }
    private void updateButtons(){
        boolean allowed=allowed();
        if(speed!=null)speed.active=allowed;
        if(stop!=null)stop.active=allowed;
        if(brake!=null)brake.active=allowed;
        if(relief!=null)relief.active=allowed;
        if(rpm!=null)rpm.setEditable(allowed);
    }
    private Button button(String action){
        return switch(action){case "speed"->speed;case "stop"->stop;case "brake"->brake;default->relief;};
    }
    private void resetPending(){
        pending="";pendingRpm=Double.NaN;
        if(speed!=null)speed.setMessage(tr("remote_speed"));
        if(stop!=null)stop.setMessage(tr("remote_stop"));
        if(brake!=null)brake.setMessage(tr("remote_brake"));
        if(relief!=null)relief.setMessage(tr("remote_relief"));
    }
    private void command(String action){
        if(!allowed())return;
        double desired=Double.NaN;
        if("speed".equals(action)){
            try{desired=Double.parseDouble(rpm.getValue().replace(',','.'));}
            catch(NumberFormatException e){resetPending();return;}
            if(!Double.isFinite(desired)||desired<0||desired>1600){resetPending();return;}
        }
        if(!pending.equals(action)||"speed".equals(action)&&Double.compare(pendingRpm,desired)!=0){
            resetPending();
            pending=action;pendingRpm=desired;
            button(action).setMessage(tr("confirm_operation"));
            return;
        }
        var req=new CompoundTag();
        req.putUUID("token",data.getUUID("token"));
        req.putString("action",action);
        req.putBoolean("confirmed",true);
        req.putLong("expectedTarget",new BlockPos(data.getInt("x"),data.getInt("y"),data.getInt("z")).asLong());
        if("speed".equals(action))req.putDouble("rpm",desired);
        resetPending();
        LabNetwork.request(pos,true,req);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        super.tick();age++;
        if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());
        if(age==101)updateButtons();
    }
    private void line(GuiGraphics g,String text,int xx,int yy,int max,int color){
        g.drawString(font,font.plainSubstrByWidth(text,max),x+xx,y+yy,color,false);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);
        g.fill(x-1,y-1,x+W+1,y+H+1,0xff607983);
        g.fill(x,y,x+W,y+H,0xff24313b);
        g.fill(x,y+30,x+W,y+32,0xff78a4ad);
        line(g,title.getString(),13,12,340,0xffecf2f4);
        line(g,tr("operator_link").getString()+": "+data.getInt("x")+", "+data.getInt("y")+", "+data.getInt("z"),
                13,43,345,0xffc7dce3);
        line(g,tr("bus_status").getString()+": "+data.getString("routeStatus"),13,58,345,0xffd6d8be);
        String current=data.getBoolean("controlTargetRpmValid")
                ?String.format(Locale.ROOT,"%.2f rpm",data.getDouble("controlTargetRpm")):"---";
        line(g,tr("measured_setpoint").getString()+": "+current,13,75,343,0xffb3ddc9);
        line(g,tr("target_rpm").getString(),13,96,128,0xffe3e9e5);
        line(g,tr("operator_interlocks").getString(),13,195,345,0xffe5c98f);
        if(!allowed())line(g,tr("operator_denied").getString(),13,209,345,0xffffaaaa);
        super.render(g,mx,my,pt);
    }
}
