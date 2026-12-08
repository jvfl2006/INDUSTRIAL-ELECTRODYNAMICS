package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;

/** Live read-only game display. Never applies a configuration packet. */
final class ThreePhaseObservationScreen extends Screen {
    private static final int W=300,H=180;
    private static final int[] COLORS={0xffd69b61,0xffe2c66f,0xffd58b8b};
    private final BlockPos pos;
    private CompoundTag data;
    private int x,y,ticks,age;
    private ThreePhaseObservationScreen(BlockPos pos,CompoundTag data){
        super(Component.translatable("block.industrialelectrodynamics.three_phase_observation_panel"));
        this.pos=pos;this.data=data;
    }
    static void receive(LabNetwork.Panel packet){
        var mc=Minecraft.getInstance();
        if(packet.open())mc.setScreen(new ThreePhaseObservationScreen(packet.pos(),packet.data()));
        else if(mc.screen instanceof ThreePhaseObservationScreen screen&&screen.pos.equals(packet.pos())){
            screen.data=packet.data();screen.age=0;
        }
    }
    private static Component tr(String key,Object... args){return Component.translatable("ied.phase_observer."+key,args);}
    private boolean fresh(){return age<=100;}
    boolean graphicalFixtureReady(){return NativePreviewPolicy.clientSmokeEnabled()&&fresh()&&data.getString("kind").equals("phase_observation")&&data.getList("phases",10).size()==3;}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;clearWidgets();
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+216,y+151,72,20).build());
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();age++;if(++ticks%20==0)LabNetwork.request(pos,false,new CompoundTag());}
    private void text(GuiGraphics g,String text,int dx,int dy,int max,int color){
        g.drawString(font,font.plainSubstrByWidth(text,max),x+dx,y+dy,color,false);
    }
    private static String number(double value){return String.format(Locale.ROOT,"%.4g",value);}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff8c999e);g.fill(x,y,x+W,y+H,0xff263036);
        g.fill(x,y+24,x+W,y+26,0xff72d8f5);
        text(g,title.getString(),12,9,276,0xffeee7d5);
        String status=fresh()?data.getString("status"):"stale";
        text(g,tr(status).getString(),12,34,276,status.equals("measured")?0xffa5e3b2:0xffe4c77d);
        var rows=data.getList("phases",10);
        for(int i=0;i<3;i++){
            int yy=51+i*30;var row=i<rows.size()?rows.getCompound(i):new CompoundTag();
            g.fill(x+12,y+yy,x+288,y+yy+26,0xff34434a);
            g.fill(x+12,y+yy,x+16,y+yy+26,COLORS[i]);
            text(g,String.valueOf((char)('A'+i)),23,yy+9,12,COLORS[i]);
            if(fresh()&&row.getBoolean("measured")){
                text(g,number(row.getDouble("vrms"))+" V RMS",45,yy+9,118,0xffeee7d5);
                text(g,number(row.getDouble("irms"))+" A RMS",166,yy+9,117,0xffeee7d5);
            }else text(g,tr("no_sample").getString(),45,yy+9,240,0xffaebdc0);
        }
        text(g,tr("read_only").getString(),12,157,198,0xffaebdc0);
        super.render(g,mx,my,pt);
    }
}
