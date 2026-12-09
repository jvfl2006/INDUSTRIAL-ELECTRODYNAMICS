package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Locale;
import io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Temporary operator-only commissioning controls, read-only telemetry for everyone else. */
final class BatteryTestScreen extends Screen {
    private static final int W=320,H=232,FG=0xffdce8ec,MUTED=0xff96aab5,GREEN=0xff70e0b2;
    private final BlockPos pos;private CompoundTag data;private BatteryChemistry selection;private EditBox soc;
    private int x,y,ticks,sinceReply;private Button choose,commissionButton;private String error="";
    private BatteryTestScreen(BlockPos pos,CompoundTag d){
        super(Component.literal(tr("title")));this.pos=pos;data=d;selection=BatteryChemistry.valueOf(d.getString("chemistry"));
    }
    static void receive(LabNetwork.Panel p){
        var mc=Minecraft.getInstance();
        if(p.open())mc.setScreen(new BatteryTestScreen(p.pos(),p.data()));
        else if(mc.screen instanceof BatteryTestScreen s&&s.pos.equals(p.pos())){s.data=p.data();s.sinceReply=0;s.refresh();}
    }
    private static String tr(String key){return Component.translatable("ied.battery_test.ui."+key).getString();}
    private boolean fresh(){return sinceReply<=100;}
    private void refresh(){if(choose==null)return;boolean e=fresh()&&data.getBoolean("editable")&&data.getBoolean("creativeCommission");choose.active=commissionButton.active=e;soc.setEditable(e);}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;boolean edit=data.getBoolean("editable");
        choose=addRenderableWidget(Button.builder(Component.literal(selection.name()),b->{
            var values=BatteryChemistry.values();selection=values[(selection.ordinal()+1)%values.length];b.setMessage(Component.literal(selection.name()));
        }).bounds(x+10,y+37,110,20).build());
        soc=new EditBox(font,x+127,y+37,57,20,Component.literal("SOC %"));soc.setValue(String.format(Locale.ROOT,"%.2f",100*data.getDouble("soc")));soc.setMaxLength(10);soc.setEditable(edit);addRenderableWidget(soc);
        commissionButton=addRenderableWidget(Button.builder(Component.literal(tr("reset")),b->commission()).bounds(x+192,y+37,118,20).build());
        addRenderableWidget(Button.builder(Component.literal(tr("close")),b->onClose()).bounds(x+243,y+H-23,67,18).build());refresh();
    }
    private void commission(){
        if(!fresh()||!data.getBoolean("editable")||!data.getBoolean("creativeCommission"))return;
        try{
            double s=Double.parseDouble(soc.getValue().replace(',','.'))/100;
            if(!Double.isFinite(s)||s<0||s>1)throw new IllegalArgumentException();
            var t=new CompoundTag();t.putString("chemistry",selection.name());t.putDouble("soc",s);t.putBoolean("commission",true);
            LabNetwork.request(pos,true,t);error="";
        }catch(IllegalArgumentException e){error=tr("soc_error");}
    }
    @Override public void tick(){super.tick();if(++sinceReply==101)refresh();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public boolean isPauseScreen(){return false;}
    private String n(String k){return fresh()&&data.contains(k,99)&&Double.isFinite(data.getDouble(k))?String.format(Locale.ROOT,"%.3f",data.getDouble(k)):"--";}
    private String m(String k){return fresh()&&!data.getBoolean("numericalSuspended")&&data.getBoolean("measured")?n(k):"--";}
    private void row(GuiGraphics g,int dy,String a,String b){g.drawString(font,font.plainSubstrByWidth(a,150),x+10,y+dy,FG,false);g.drawString(font,font.plainSubstrByWidth(b,146),x+164,y+dy,FG,false);}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff72838a);g.fill(x,y,x+W,y+H,0xff233039);
        g.fill(x,y,x+W,y+25,0xff394c56);g.drawString(font,font.plainSubstrByWidth(title.getString(),W-130),x+10,y+8,FG,false);
        String status=!fresh()?tr("stale"):data.getString("state");g.drawString(font,status,x+W-10-font.width(status),y+8,data.getBoolean("failed")?0xffff8274:GREEN,false);
        g.drawString(font,tr("setup"),x+10,y+26,MUTED,false);
        g.drawString(font,data.getString("chemistry")+" | "+data.getString("reference"),x+10,y+59,MUTED,false);
        row(g,72,"SOC "+String.format(Locale.ROOT,"%.5f%%",data.getDouble("soc")*100),"SOH "+String.format(Locale.ROOT,"%.3f%%",data.getDouble("soh")*100));
        g.fill(x+10,y+83,x+310,y+90,0xff10191d);
        g.fill(x+10,y+83,x+10+(int)(300*Math.max(0,Math.min(1,data.getDouble("soc")))),y+90,GREEN);
        row(g,96,tr("terminal")+m("voltage")+" V",tr("current")+m("current")+" A");
        row(g,108,tr("power")+m("power")+" W","OCV "+n("ocv")+" V");
        row(g,120,"R0 "+String.format(Locale.ROOT,"%.3f mOhm",data.getDouble("resistance")*1000),"Vp "+n("polarization")+" V");
        row(g,132,tr("remaining")+n("remainingAh")+" Ah",tr("capacity")+n("capacity")+" Ah");
        row(g,144,tr("chemical")+String.format(Locale.ROOT,"%.2f Wh",data.getDouble("chemicalJ")/3600),"RC "+n("rcJ")+" J");
        row(g,156,tr("heat")+n("heatJ")+" J",tr("net")+n("terminalJ")+" J");
        row(g,168,tr("temp")+n("temperature")+" C",tr("damage")+String.format(Locale.ROOT,"%.3f%%",data.getDouble("damage")*100));
        row(g,180,tr("cycles")+n("cycles"),"dt "+(data.getBoolean("measured")?String.format(Locale.ROOT,"%.3f ms",1000*data.getDouble("dt")):"--"));
        g.drawString(font,tr("charge")+n("chargeV")+tr("cutoff")+n("cutV")+tr("no_bms"),x+10,y+193,MUTED,false);
        String warning=error.isEmpty()?data.getString("fault"):error;
        if(!warning.isEmpty())g.drawString(font,font.plainSubstrByWidth(warning,225),x+10,y+209,0xffff8274,false);
        super.render(g,mx,my,pt);
    }
}
