package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;
final class CellChargerScreen extends Screen {
    private static final int W=330,H=240,FG=0xffdce8ed,OK=0xff8edab1,MUTED=0xffa6b7bf,BAD=0xffff9985;
    private final BlockPos pos;private CompoundTag data;private BatteryChemistry selection;private EditBox series,parallel,amps;
    private int x,y,ticks,sinceReply;private Button chooser,apply,stop,reset;private String error="";
    private CellChargerScreen(BlockPos p,CompoundTag d){super(Component.literal(tr("title")+d.getString("rating")));pos=p;data=d;selection=BatteryChemistry.valueOf(d.getString("chemistry"));}
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new CellChargerScreen(m.pos(),m.data()));else if(mc.screen instanceof CellChargerScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.sinceReply=0;s.refresh();}}
    private static String tr(String key){return Component.translatable("ied.cell_charger.ui."+key).getString();}
    private boolean fresh(){return sinceReply<=100;}
    private void refresh(){if(series==null)return;boolean e=fresh()&&data.getBoolean("editable"),safe=e&&!data.getBoolean("numericalSuspended");
        chooser.active=apply.active=reset.active=safe;stop.active=e;series.setEditable(safe);parallel.setEditable(safe);amps.setEditable(safe);}
    private EditBox field(String label,String v,int dx){var f=new EditBox(font,x+dx,y+171,89,18,Component.literal(label));f.setValue(v);f.setMaxLength(9);f.setEditable(data.getBoolean("editable"));return addRenderableWidget(f);}
    private Button button(String label,int dx,int dy,int w,Runnable r){return addRenderableWidget(Button.builder(Component.literal(label),b->r.run()).bounds(x+dx,y+dy,w,18).build());}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;boolean edit=data.getBoolean("editable");
        var choices=java.util.Arrays.stream(BatteryChemistry.values()).filter(c->c!=BatteryChemistry.LEAD_AGM).toList();
        chooser=addRenderableWidget(Button.builder(Component.literal(selection.name()),b->{selection=choices.get((choices.indexOf(selection)+1)%choices.size());b.setMessage(Component.literal(selection.name()));}).bounds(x+8,y+137,114,18).build());chooser.active=edit;
        series=field(tr("series"),Integer.toString(data.getInt("series")),8);parallel=field(tr("parallel"),Integer.toString(data.getInt("parallel")),119);amps=field(tr("current"),Double.toString(data.getDouble("amps")),230);
        apply=button(tr("apply"),8,195,102,()->send(true));stop=button(tr("stop"),115,195,72,()->send(false));
        reset=button(tr("reset"),192,195,70,()->{var t=new CompoundTag();t.putBoolean("reset",true);LabNetwork.request(pos,true,t);});
        button(tr("close"),263,215,59,()->onClose());refresh();
    }
    private void send(boolean enabled){
        if(!fresh()||!data.getBoolean("editable")||enabled&&data.getBoolean("numericalSuspended"))return;
        try{
            var t=new CompoundTag();t.putString("chemistry",enabled?selection.name():data.getString("chemistry"));t.putInt("series",enabled?Integer.parseInt(series.getValue()):data.getInt("series"));
            t.putInt("parallel",enabled?Integer.parseInt(parallel.getValue()):data.getInt("parallel"));t.putDouble("amps",enabled?Double.parseDouble(amps.getValue().replace(',','.')):data.getDouble("amps"));t.putBoolean("enabled",enabled);
            LabNetwork.request(pos,true,t);error="";
        }catch(IllegalArgumentException e){error=tr("invalid");}
    }
    private String n(String k){return fresh()&&data.contains(k,99)&&Double.isFinite(data.getDouble(k))?String.format(Locale.ROOT,"%.2f",data.getDouble(k)):"--";}
    private String m(String k){return fresh()&&!data.getBoolean("numericalSuspended")&&data.getBoolean("measured")?n(k):"--";}
    private void text(GuiGraphics g,String t,int dx,int dy,int color){g.drawString(font,font.plainSubstrByWidth(t,W-dx-8),x+dx,y+dy,color,false);}
    @Override public void tick(){super.tick();if(++sinceReply==101)refresh();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff64747d);g.fill(x,y,x+W,y+H,0xff26333c);g.fill(x,y,x+W,y+24,0xff46545c);
        text(g,title.getString(),8,8,FG);text(g,!fresh()?tr("stale"):data.getString("status"),8,28,!fresh()||!data.getString("fault").isEmpty()?BAD:OK);
        g.fill(x+8,y+43,x+160,y+83,0xff101a20);g.fill(x+169,y+43,x+322,y+83,0xff101a20);
        text(g,tr("input"),13,47,MUTED);text(g,m("inV")+" V / "+m("inA")+" A",13,60,OK);text(g,m("inputW")+" W",13,72,FG);
        text(g,tr("output"),174,47,MUTED);text(g,m("outV")+" V / "+m("outA")+" A",174,60,OK);text(g,m("outputW")+" W",174,72,FG);
        text(g,tr("buffer")+n("stored")+" / "+n("capacity")+" J",8,88,FG);text(g,tr("loss")+n("loss")+" J",169,88,FG);
        text(g,tr("input_j")+n("inputJ")+" J",8,101,FG);text(g,tr("output_j")+n("outputJ")+" J",169,101,FG);
        text(g,tr("target")+n("target")+" V / "+n("limit")+" A",8,114,FG);text(g,tr("delivered")+n("deliveredAh")+" Ah",169,114,FG);
        text(g,tr("mode")+data.getString("mode")+tr("no_float"),132,137,MUTED);
        text(g,tr("rated")+n("ratedW")+" W / "+n("currentMax")+" A",132,149,MUTED);
        text(g,tr("series"),8,160,MUTED);text(g,tr("parallel"),119,160,MUTED);text(g,tr("limit"),230,160,MUTED);
        text(g,"DC "+n("inputMin")+"–"+n("inputMax")+tr("max_out")+n("outputMax")+" V",8,220,MUTED);
        String fault=error.isEmpty()?data.getString("fault"):error;if(!fault.isEmpty())text(g,fault,8,126,BAD);super.render(g,mx,my,partial);
    }
}
