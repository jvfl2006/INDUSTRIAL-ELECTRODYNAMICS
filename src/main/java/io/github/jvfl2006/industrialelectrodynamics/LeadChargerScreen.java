package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;

final class LeadChargerScreen extends Screen {
    private final BlockPos pos;private CompoundTag data;private int x,y,ticks,sinceReply;
    private EditBox volts,floatV,amps;private Button apply,reset,stop;
    private static final int W=308,H=200,FG=0xffdce8ed,OK=0xff8edab1,MUTED=0xffa6b7bf,BAD=0xffff9985;
    private LeadChargerScreen(BlockPos p,CompoundTag t){super(Component.literal(tr("title")));pos=p;data=t;}
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new LeadChargerScreen(m.pos(),m.data()));else if(mc.screen instanceof LeadChargerScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.sinceReply=0;s.refresh();}}
    private static String tr(String key){return Component.translatable("ied.lead_charger.ui."+key).getString();}
    private boolean fresh(){return sinceReply<=100;}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(++sinceReply==101)refresh();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    private EditBox field(String label,String key,int dx){var f=new EditBox(font,x+dx,y+132,87,18,Component.literal(label));f.setValue(Double.toString(data.getDouble(key)));f.setMaxLength(9);addRenderableWidget(f);return f;}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;
        volts=field(tr("absorption"),"volts",10);floatV=field(tr("float"),"floatV",110);amps=field(tr("limit"),"amps",210);
        apply=addRenderableWidget(Button.builder(Component.literal(tr("apply")),b->send(true)).bounds(x+10,y+158,104,18).build());
        stop=addRenderableWidget(Button.builder(Component.literal(tr("disable")),b->send(false)).bounds(x+120,y+158,78,18).build());
        reset=addRenderableWidget(Button.builder(Component.literal(tr("reset")),b->{var t=new CompoundTag();t.putBoolean("reset",true);LabNetwork.request(pos,true,t);}).bounds(x+204,y+158,94,18).build());
        addRenderableWidget(Button.builder(Component.literal(tr("close")),b->onClose()).bounds(x+240,y+179,58,17).build());refresh();
    }
    private void refresh(){if(apply==null)return;boolean e=fresh()&&data.getBoolean("editable"),safe=e&&!data.getBoolean("numericalSuspended"),f=!data.getString("fault").isEmpty();apply.active=safe&&!f;stop.active=e&&data.getBoolean("enabled");reset.active=safe&&f;volts.setEditable(safe);floatV.setEditable(safe);amps.setEditable(safe);}
    private void send(boolean enabled){if(!fresh()||!data.getBoolean("editable")||enabled&&data.getBoolean("numericalSuspended"))return;try{var t=new CompoundTag();t.putDouble("volts",enabled?Double.parseDouble(volts.getValue().replace(',','.')):data.getDouble("volts"));t.putDouble("floatV",enabled?Double.parseDouble(floatV.getValue().replace(',','.')):data.getDouble("floatV"));t.putDouble("amps",enabled?Double.parseDouble(amps.getValue().replace(',','.')):data.getDouble("amps"));t.putBoolean("enabled",enabled);LabNetwork.request(pos,true,t);}catch(NumberFormatException e){if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.displayClientMessage(Component.literal(tr("invalid")),false);}}
    private void line(GuiGraphics g,String s,int dx,int dy,int c){g.drawString(font,font.plainSubstrByWidth(s,W-dx-8),x+dx,y+dy,c,false);}
    private String n(double v){return fresh()&&Double.isFinite(v)?String.format(Locale.ROOT,"%.2f",v):"--";}
    private String val(String key){return fresh()&&!data.getBoolean("numericalSuspended")&&data.getBoolean("measured")?n(data.getDouble(key)):"--";}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff84939b);g.fill(x,y,x+W,y+H,0xff26333c);g.fill(x+2,y+2,x+W-2,y+24,0xff46545c);
        line(g,title.getString(),10,8,FG);line(g,!fresh()?tr("stale"):data.getString("status"),10,30,!fresh()||!data.getString("fault").isEmpty()?BAD:OK);
        g.fill(x+10,y+44,x+150,y+87,0xff101d24);g.fill(x+158,y+44,x+298,y+87,0xff101d24);
        line(g,tr("input"),16,50,MUTED);line(g,val("inV")+" V / "+val("inA")+" A",16,63,OK);
        line(g,tr("output"),164,50,MUTED);line(g,val("outV")+" V / "+val("outA")+" A",164,63,OK);
        line(g,tr("target")+val("target")+" V / "+val("limit")+" A",164,76,FG);
        line(g,tr("buffer")+n(data.getDouble("storedJ"))+" J / 500 J",10,92,FG);
        line(g,tr("loss")+n(data.getDouble("lossJ"))+" J",10,104,MUTED);
        if(!data.getString("fault").isEmpty())line(g,data.getString("fault"),155,92,BAD);
        line(g,tr("absorption"),10,121,MUTED);line(g,tr("float"),110,121,MUTED);line(g,tr("limit"),210,121,MUTED);
        line(g,tr("range"),10,183,MUTED);super.render(g,mx,my,pt);
    }
}
