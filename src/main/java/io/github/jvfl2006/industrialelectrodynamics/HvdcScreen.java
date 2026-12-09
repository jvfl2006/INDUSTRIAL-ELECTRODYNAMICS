package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Nine bilingual operational pages; positions are relative to controller facing. */
final class HvdcScreen extends Screen {
    private static final int W=356,H=232,FG=0xffe4eaf1,MUTED=0xff9badb7,OK=0xff8edab1,BAD=0xffff9985;
    private static final String[] TABS={"summary","ac","dc","valves","cooling","filters","protection","control","ledger"};
    private static final int[] TAB_COLORS={0xff9cdeb1,0xff80c3e8,0xffe3c478,0xffb6a8ed,0xff9bd5de,0xff9eaaff,0xffff9985,0xffc3a5ff,0xff8fd6af};
    private final BlockPos pos;
    private CompoundTag data;
    private int page,ticks,sinceReply,x,y,valveIndex;
    private EditBox ac,dc,hz;
    private Button stop,directionButton;
    private final List<Button> edits=new ArrayList<>();
    private boolean direction;
    private String acDraft,dcDraft,hzDraft,error="";
    static void receive(LabNetwork.Panel m){
        var mc=Minecraft.getInstance();
        if(mc.screen instanceof HvdcScreen s&&s.pos.equals(m.pos())){
            s.data=m.data();s.sinceReply=0;
            s.valveIndex=Math.min(s.valveIndex,Math.max(0,s.data.getInt("valves")-1));
            s.refresh();
        }else if(m.open())mc.setScreen(new HvdcScreen(m.pos(),m.data()));
    }
    private HvdcScreen(BlockPos p,CompoundTag d){
        super(Component.translatable("block.industrialelectrodynamics."+d.getString("device")));
        pos=p;data=d;direction=d.getBoolean("acToDc");
        acDraft=Double.toString(d.getDouble("acTarget"));dcDraft=Double.toString(d.getDouble("dcTarget"));hzDraft=Double.toString(d.getDouble("hz"));
    }
    private static Component tr(String k,Object... args){return Component.translatable("ied.hvdc.ui."+k,args);}
    private static String t(String k,Object... args){return tr(k,args).getString();}
    private boolean fresh(){return sinceReply<=100;}
    private boolean editable(){return fresh()&&data.getBoolean("editable");}
    private Button button(Component label,int dx,int dy,int w,Runnable r){
        var b=addRenderableWidget(Button.builder(label,v->r.run()).bounds(x+dx,y+dy,w,18).build());
        b.setTooltip(Tooltip.create(label));return b;
    }
    private void edit(String label,int dx,int dy,int w,Runnable r){edits.add(button(tr(label),dx,dy,w,r));}
    private EditBox field(String key,int dx,String value,java.util.function.Consumer<String> save){
        var b=new EditBox(font,x+dx,y+105,105,18,tr(key));
        b.setMaxLength(16);b.setValue(value);b.setResponder(save);return addRenderableWidget(b);
    }
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;edits.clear();ac=dc=hz=null;directionButton=null;
        for(int j=0;j<TABS.length;j++){final int k=j;button(tr(TABS[j]),5+(j%5)*69,26+(j/5)*21,68,()->select(k));}
        stop=button(tr("stop"),8,206,86,()->send("stop"));
        button(Component.translatable("ied.ui.close"),277,206,71,()->onClose());
        if(page==7){
            ac=field("target_ac",8,acDraft,v->acDraft=v);
            dc=field("target_dc",125,dcDraft,v->dcDraft=v);
            hz=field("target_hz",242,hzDraft,v->hzDraft=v);
            directionButton=button(Component.literal(direction?"AC → DC":"DC → AC"),8,132,105,()->{
                direction=!direction;directionButton.setMessage(Component.literal(direction?"AC → DC":"DC → AC"));
            });edits.add(directionButton);
            edit("apply",125,132,105,()->send("apply"));
        }
        if(page==3){
            button(tr("previous"),8,180,110,()->valveIndex=Math.floorMod(valveIndex-1,Math.max(1,data.getInt("valves"))));
            button(tr("next"),125,180,110,()->valveIndex=(valveIndex+1)%Math.max(1,data.getInt("valves")));
            edit("replace",242,180,105,()->{if(!editable()||data.getInt("valves")<=0)return;var n=new CompoundTag();n.putInt("replaceValve",valveIndex);LabNetwork.request(pos,true,n);});
        }
        if(page==5)edit("compensation",8,180,145,()->{if(!editable())return;var n=new CompoundTag();n.putInt("compensation",data.getInt("compensation")==1?-1:data.getInt("compensation")+1);LabNetwork.request(pos,true,n);});
        if(page==6)edit("reset",8,180,145,()->send("reset"));
        refresh();
    }
    private void select(int k){page=k;error="";rebuildWidgets();}
    private void refresh(){
        boolean available=editable(),safe=available&&!data.getBoolean("numericalSuspended");
        if(stop!=null)stop.active=available;
        for(var b:edits)b.active=safe;
        if(ac!=null){ac.setEditable(safe);dc.setEditable(safe);hz.setEditable(safe);}
    }
    private void send(String command){
        if(!editable())return;
        var n=new CompoundTag();
        if(command.equals("apply")){
            if(data.getBoolean("numericalSuspended"))return;
            try{
                double a=Double.parseDouble(acDraft.replace(',','.')),d=Double.parseDouble(dcDraft.replace(',','.')),f=Double.parseDouble(hzDraft.replace(',','.'));
                if(!Double.isFinite(a)||!Double.isFinite(d)||!Double.isFinite(f)||a<=0||d<=0||f<=0)throw new NumberFormatException();
                n.putDouble("acTarget",a);n.putDouble("dcTarget",d);n.putDouble("hz",f);
            }catch(NumberFormatException e){error=t("invalid");return;}
            n.putBoolean("enabled",true);n.putBoolean("acToDc",direction);
        }else n.putBoolean(command,true);
        error="";LabNetwork.request(pos,true,n);
    }
    @Override public void tick(){super.tick();if(++sinceReply==101)refresh();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public boolean isPauseScreen(){return false;}
    private String v(String k,String unit){return fresh()&&data.contains(k,99)&&Double.isFinite(data.getDouble(k))?EngineeringDisplay.quantity(data.getDouble(k),unit):"-- "+unit;}
    private String sample(String k,String unit){return data.getBoolean("numericalSuspended")||!data.getBoolean("measured")?"-- "+unit:v(k,unit);}
    private String number(String k){return fresh()&&data.contains(k,99)?Integer.toString(data.getInt(k)):"--";}
    private String status(){
        if(!fresh())return t("stale");
        if(data.getBoolean("numericalSuspended"))return t("suspended");
        String s=data.getString("status");
        return switch(s){case "UNFORMED","STOPPED","TRIPPED","PRECHARGE","TRANSFER","READY"->t("status_"+s.toLowerCase(Locale.ROOT));default->s;};
    }
    private void line(GuiGraphics g,String text,int dx,int dy,int color){
        g.drawString(font,font.plainSubstrByWidth(text,W-dx-8),x+dx,y+dy,color,false);
    }
    private void rows(GuiGraphics g,String... rows){
        int top=86;
        for(String row:rows){
            for(var text:font.split(Component.literal(row),W-16)){
                if(top>175)return;
                g.drawString(font,text,x+8,y+top,FG,false);top+=10;
            }
            top+=3;
        }
    }
    boolean graphicalFixtureReady(){return NativePreviewPolicy.clientSmokeEnabled()&&!data.getString("device").isEmpty()&&data.getInt("valves")>0;}
    void graphicalFixtureTab(int selected){if(!NativePreviewPolicy.clientSmokeEnabled()||selected<0||selected>=TABS.length)throw new IllegalArgumentException("fixture tab");select(selected);}
    void graphicalFixtureFreshness(){
        if(!NativePreviewPolicy.clientSmokeEnabled())throw new IllegalStateException("fixture only");
        select(7);sinceReply=101;refresh();
        if(stop.active||edits.stream().anyMatch(b->b.active))throw new IllegalStateException("stale HVDC edit");
        sinceReply=0;refresh();if(stop.active!=editable())throw new IllegalStateException("HVDC recovery");select(0);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x,y,x+W,y+H,0xff26333c);g.fill(x,y,x+W,y+22,0xff46545c);
        line(g,title.getString(),8,7,FG);
        line(g,status()+" | "+(data.getBoolean("formed")?t("formed"):t("unformed")),8,72,!fresh()||!data.getString("fault").isEmpty()||data.getBoolean("numericalSuspended")?BAD:data.getBoolean("formed")?OK:0xffe3c478);
        if(fresh())switch(page){
            case 0->rows(g,t("ac_nom",v("acRating","V")),t("dc_nom",v("dcRating","V")),t("power",v("watts","W")),t("transfer",sample("outputW","W")),t("stored",v("storedJ","J")));
            case 1->rows(g,t("ac_interface"),t("ac_vector",sample("acV","V")),t("ac_current",sample("acI","A")),t("freq",v("hz","Hz")),t("valve_ac",sample("valveAcV","V")),t("transformers"),t("no_neutral"));
            case 2->rows(g,t("dc_voltage",sample("dcV","V")),t("dc_current",sample("dcI","A")),t("stored",v("storedJ","J")),t("capacity",v("capacityJ","J")),t("valve_dc",sample("valveDcV","V")),t("earth_note"));
            case 3->{
                var modules=data.getList("valveHistory",10);var m=modules.size()>valveIndex?modules.getCompound(valveIndex):new CompoundTag();
                rows(g,t("tiers",number("tiers")),t("valve",valveIndex+1,number("valves"),valveIndex/Math.max(1,data.getInt("tiers"))+1),
                    t("valve_temp",m.contains("temperature",99)?EngineeringDisplay.quantity(m.getDouble("temperature"),"°C"):"--",m.contains("damage",99)?String.format(Locale.ROOT,"%.2f%%",100*m.getDouble("damage")):"--"),
                    t("rows"),t("caps"),t("failed",number("failedValves")));
            }
            case 4->rows(g,t("coolers",number("coolers")),t("coolers_pos",number("coolers")),t("coolant",v("temperature","°C")),t("hottest",v("valveMaxT","°C")),t("thermal"));
            case 5->rows(g,t("ac_bay"),t("dc_bay"),t("comp_state",t(data.getInt("compensation")==1?"capacitive":data.getInt("compensation")==-1?"inductive":"off")),t("vars",v("estimatedVar","var")),t("bank",v("reactiveEnergy","J"),v("reactiveLoss","J")),t("bank_note"));
            case 6->rows(g,t("fault",data.getString("fault").isEmpty()?t("none"):data.getString("fault")),t("current_rating",v("amps","A")),t("interlocks"),t("reverse_note"));
            case 7->{line(g,t("target_ac"),8,93,MUTED);line(g,t("target_dc"),125,93,MUTED);line(g,t("target_hz"),242,93,MUTED);line(g,t("reverse_note"),8,160,MUTED);}
            case 8->rows(g,t("input",v("inputJ","J")),t("output",v("outputJ","J")),t("loss",v("lossJ","J")),t("unresolved",v("unresolvedJ","J")),t("stored",v("storedJ","J")),t("interface",v("interfaceEnergy","J"),v("interfaceLoss","J")),t("ledger_note"));
        }
        if(!error.isEmpty())line(g,error,8,194,BAD);
        super.render(g,mx,my,pt);
        for(int j=0;j<TABS.length;j++){int xx=x+5+(j%5)*69,yy=y+26+(j/5)*21;g.fill(xx,yy+18,xx+68,yy+20,j==page?TAB_COLORS[j]:0xff465358);}
    }
}
