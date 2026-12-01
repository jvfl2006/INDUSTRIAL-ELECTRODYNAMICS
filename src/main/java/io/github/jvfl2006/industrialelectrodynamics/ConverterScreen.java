package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;

final class ConverterScreen extends Screen {
    private static final int W=320,H=215;
    private final BlockPos pos;private CompoundTag data;private int x,y,ticks;private Button reset;
    ConverterScreen(BlockPos p,CompoundTag n){super(Component.translatable("block.industrialelectrodynamics."+n.getString("device")));pos=p;data=n;}
    static void receive(LabNetwork.Panel m){
        var mc=Minecraft.getInstance();
        if(m.open())mc.setScreen(new ConverterScreen(m.pos(),m.data()));
        else if(mc.screen instanceof ConverterScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.refresh();}
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;
        reset=addRenderableWidget(Button.builder(Component.literal("Reset fault"),b->{var n=new CompoundTag();n.putBoolean("reset",true);LabNetwork.request(pos,true,n);}).bounds(x+12,y+184,100,20).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+230,y+184,78,20).build());refresh();
    }
    private void refresh(){if(reset!=null)reset.active=data.getBoolean("editable")&&data.getBoolean("fault")&&data.getDouble("heat")<25;}
    private void text(GuiGraphics g,String s,int a,int b,int col){g.drawString(font,s,x+a,y+b,col,false);}
    private String val(String key,String unit){return data.getBoolean("measured")?String.format(Locale.ROOT,"%.2f %s",data.getDouble(key),unit):"--";}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff819092);g.fill(x,y,x+W,y+H,0xff293438);g.fill(x+2,y+2,x+W-2,y+24,0xff465459);
        int green=0xffa1dfb3,muted=0xffb3c0ba,red=0xffee846e;
        text(g,title.getString(),10,8,0xfff0e9d9);
        boolean fault=data.getBoolean("fault"),formed=data.getBoolean("formed");
        text(g,!formed?"CABINET INCOMPLETE":fault?"FAULT / OUTPUT OPEN":"PASSIVE DIODE BRIDGE",12,32,fault||!formed?red:green);
        g.fill(x+10,y+47,x+155,y+122,0xff101e23);g.fill(x+163,y+47,x+310,y+122,0xff101e23);
        text(g,"AC INPUT / RMS",17,55,muted);text(g,"AB "+val("ab","V"),17,70,green);
        if(data.getInt("phases")==3){text(g,"BC "+val("bc","V"),17,84,green);text(g,"CA "+val("ca","V"),17,98,green);}
        text(g,"DC OUTPUT / MEAN",170,55,muted);text(g,val("vdc","V")+"  "+val("idc","A"),170,70,green);text(g,"RMS "+val("vrms","V"),170,84,green);text(g,val("watts","W"),170,98,green);
        text(g,"Loss "+val("lossW","W")+" | Input "+val("inputW","W"),12,132,muted);
        text(g,String.format(Locale.ROOT,"Heat index %.1f | Rating %.0f A",data.getDouble("heat"),data.getDouble("rating")),12,146,muted);
        g.fill(x+12,y+160,x+308,y+166,0xff111c1f);g.fill(x+12,y+160,x+12+(int)(296*Math.min(1,data.getDouble("load"))),y+166,green);
        text(g,"Unfiltered DC - external filter capacitor optional",12,171,muted);super.render(g,mx,my,pt);
    }
}
