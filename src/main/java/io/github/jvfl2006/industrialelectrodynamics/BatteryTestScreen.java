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
    private int x,y,ticks;private String error="";
    private BatteryTestScreen(BlockPos pos,CompoundTag d){
        super(Component.literal("Battery Core / TEST"));this.pos=pos;data=d;selection=BatteryChemistry.valueOf(d.getString("chemistry"));
    }
    static void receive(LabNetwork.Panel p){
        var mc=Minecraft.getInstance();
        if(p.open())mc.setScreen(new BatteryTestScreen(p.pos(),p.data()));
        else if(mc.screen instanceof BatteryTestScreen s&&s.pos.equals(p.pos()))s.data=p.data();
    }
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;boolean edit=data.getBoolean("editable");
        addRenderableWidget(Button.builder(Component.literal(selection.name()),b->{
            var values=BatteryChemistry.values();selection=values[(selection.ordinal()+1)%values.length];b.setMessage(Component.literal(selection.name()));
        }).bounds(x+10,y+34,110,20).build()).active=edit;
        soc=new EditBox(font,x+127,y+34,57,20,Component.literal("SOC %"));soc.setValue(String.format(Locale.ROOT,"%.2f",100*data.getDouble("soc")));soc.setMaxLength(10);soc.setEditable(edit);addRenderableWidget(soc);
        addRenderableWidget(Button.builder(Component.literal("Reset test pack"),b->commission()).bounds(x+192,y+34,118,20).build()).active=edit;
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(x+243,y+H-23,67,18).build());
    }
    private void commission(){
        try{
            double s=Double.parseDouble(soc.getValue().replace(',','.'))/100;
            if(!Double.isFinite(s)||s<0||s>1)throw new IllegalArgumentException();
            var t=new CompoundTag();t.putString("chemistry",selection.name());t.putDouble("soc",s);t.putBoolean("commission",true);
            LabNetwork.request(pos,true,t);error="";
        }catch(IllegalArgumentException e){error="SOC must be 0–100%";}
    }
    @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public boolean isPauseScreen(){return false;}
    private String n(String k){return String.format(Locale.ROOT,"%.3f",data.getDouble(k));}
    private String m(String k){return data.getBoolean("measured")?n(k):"--";}
    private void row(GuiGraphics g,int dy,String a,String b){g.drawString(font,a,x+10,y+dy,FG,false);g.drawString(font,b,x+164,y+dy,FG,false);}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff72838a);g.fill(x,y,x+W,y+H,0xff233039);
        g.fill(x,y,x+W,y+25,0xff394c56);g.drawString(font,title,x+10,y+8,FG,false);
        String status=data.getString("state");g.drawString(font,status,x+W-10-font.width(status),y+8,data.getBoolean("failed")?0xffff8274:GREEN,false);
        g.drawString(font,"Creative operator setup (resets state) / SOC %",x+10,y+26,MUTED,false);
        g.drawString(font,data.getString("chemistry")+" | "+data.getString("reference"),x+10,y+59,MUTED,false);
        row(g,72,"SOC "+String.format(Locale.ROOT,"%.5f%%",data.getDouble("soc")*100),"SOH "+String.format(Locale.ROOT,"%.3f%%",data.getDouble("soh")*100));
        g.fill(x+10,y+83,x+310,y+90,0xff10191d);
        g.fill(x+10,y+83,x+10+(int)(300*Math.max(0,Math.min(1,data.getDouble("soc")))),y+90,GREEN);
        row(g,96,"Terminal "+m("voltage")+" V","I out "+m("current")+" A");
        row(g,108,"P out "+m("power")+" W","OCV "+n("ocv")+" V");
        row(g,120,"R0 "+String.format(Locale.ROOT,"%.3f mOhm",data.getDouble("resistance")*1000),"Vp "+n("polarization")+" V");
        row(g,132,"Remaining "+n("remainingAh")+" Ah","Capacity "+n("capacity")+" Ah");
        row(g,144,"Chemical "+String.format(Locale.ROOT,"%.2f Wh",data.getDouble("chemicalJ")/3600),"RC "+n("rcJ")+" J");
        row(g,156,"Heat "+n("heatJ")+" J","Net out "+n("terminalJ")+" J");
        row(g,168,"Temp "+n("temperature")+" C","Damage "+String.format(Locale.ROOT,"%.3f%%",data.getDouble("damage")*100));
        row(g,180,"Cycles "+n("cycles"),"dt "+(data.getBoolean("measured")?String.format(Locale.ROOT,"%.3f ms",1000*data.getDouble("dt")):"--"));
        g.drawString(font,"Charge (+V) "+n("chargeV")+" V | cutoff "+n("cutV")+" V | NO BMS",x+10,y+193,MUTED,false);
        String warning=error.isEmpty()?data.getString("fault"):error;
        if(!warning.isEmpty())g.drawString(font,warning,x+10,y+209,0xffff8274,false);
        super.render(g,mx,my,pt);
    }
}
