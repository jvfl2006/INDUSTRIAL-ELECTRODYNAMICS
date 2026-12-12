package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

public final class LabScreen extends Screen {
    private static final int W=310,H=224;
    private static final int TEXT=0xffdce8ec,MUTED=0xff91a7ae,ACCENT=0xff70e0b2;
    private final BlockPos pos;
    private CompoundTag data;
    private final String kind;
    private final Map<String,EditBox> fields=new LinkedHashMap<>();
    private boolean ac,enabled,eventsTab,qualityTab;
    private int x,y,ticks,sinceReply;
    private String error="";
    private Button mode,power,meterRange;
    private LabScreen(BlockPos pos,CompoundTag data){
        super(Component.translatable("block.industrialelectrodynamics."+("source".equals(data.getString("kind"))?"programmable_source":data.getString("kind"))));
        this.pos=pos;this.data=data;kind=data.getString("kind");ac=data.getBoolean("ac");enabled=data.getBoolean("enabled");
    }
    static void receive(LabNetwork.Panel p){
        if(p.data()==null)return;
        var mc=Minecraft.getInstance();
        if(p.open())mc.setScreen(new LabScreen(p.pos(),p.data()));
        else if(mc.screen instanceof LabScreen s&&s.pos.equals(p.pos())){s.data=p.data();s.sinceReply=0;if(s.meterRange!=null){s.meterRange.setMessage(s.rangeLabel());s.meterRange.active=s.data.getBoolean("editable");}}
    }
    private static Component tr(String k){return Component.translatable("ied.ui."+k);}
    boolean graphicalFixtureReady(){return quality()&&data.contains("qualityHistory",10);}
    void graphicalFixtureTab(int tab){if(!quality()||tab<0||tab>2)throw new IllegalArgumentException("quality fixture tab");eventsTab=tab==1;qualityTab=tab==2;init();}
    private boolean source(){return "source".equals(kind);}
    private boolean resistor(){return data.getBoolean("resistor");}
    private boolean passive(){return "industrial_capacitor".equals(kind)||"industrial_reactor".equals(kind);}
    private boolean quality(){return "industrial_quality_recorder".equals(kind);}
    private boolean recorder(){return quality()||"experimental_voltage_recorder".equals(kind);}
    private boolean scope(){return "oscilloscope".equals(kind)||recorder();}
    private boolean ammeter(){return "ammeter".equals(kind);}
    private Component rangeLabel(){return Component.literal(data.getBoolean("highVoltage")?"HV | 10 MV / 1 TΩ":"LV | 1 kV / 10 MΩ");}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;fields.clear();clearWidgets();
        if(source()){
            mode=addRenderableWidget(Button.builder(Component.literal(ac?"AC / CA":"DC / CC"),b->{ac=!ac;b.setMessage(Component.literal(ac?"AC / CA":"DC / CC"));updateFields();}).bounds(x+12,y+29,78,20).build());
            power=addRenderableWidget(Button.builder(tr(enabled?"output_on":"output_off"),b->{enabled=!enabled;b.setMessage(tr(enabled?"output_on":"output_off"));}).bounds(x+96,y+29,88,20).build());
            field("volts",12,68,87);field("hz",111,68,87);field("phase",210,68,87);
            field("resistance",12,103,137);field("trip",160,103,137);
            addRenderableWidget(Button.builder(tr("apply"),b->apply()).bounds(x+12,y+133,140,20).build()).active=data.getBoolean("editable");
            addRenderableWidget(Button.builder(tr("reset"),b->reset()).bounds(x+160,y+133,137,20).build());
            updateFields();
        }else if(resistor()&&!data.getBoolean("luminaire")){
            field("resistance",12,54,90);
            addRenderableWidget(Button.builder(tr("apply_short"),b->apply()).bounds(x+108,y+54,91,19).build()).active=data.getBoolean("editable")&&!data.getBoolean("failed");
            addRenderableWidget(Button.builder(tr("reset_short"),b->reset()).bounds(x+205,y+54,92,19).build());
        }else if(passive()){
            field("value",12,65,137);field("resistance",160,65,137);
            addRenderableWidget(Button.builder(tr("apply"),b->apply()).bounds(x+12,y+97,140,20).build()).active=data.getBoolean("editable");
            addRenderableWidget(Button.builder(tr("reset"),b->reset()).bounds(x+160,y+97,137,20).build());
        }
        meterRange=null;
        if("multimeter".equals(kind))meterRange=addRenderableWidget(Button.builder(rangeLabel(),b->{var t=new CompoundTag();t.putBoolean("highVoltage",!data.getBoolean("highVoltage"));LabNetwork.request(pos,true,t);}).bounds(x+12,y+H-24,174,18).build());
        if(meterRange!=null)meterRange.active=data.getBoolean("editable");
        if(recorder()){
            int size=quality()?67:96;
            addRenderableWidget(Button.builder(tr("waveform_tab"),b->{eventsTab=qualityTab=false;init();}).bounds(x+12,y+H-24,size,18).build()).active=eventsTab||qualityTab;
            addRenderableWidget(Button.builder(tr("events_tab"),b->{eventsTab=true;qualityTab=false;init();}).bounds(x+17+size,y+H-24,size,18).build()).active=!eventsTab;
            if(quality())addRenderableWidget(Button.builder(tr("quality_tab"),b->{qualityTab=true;eventsTab=false;init();}).bounds(x+22+2*size,y+H-24,size,18).build()).active=!qualityTab;
        }
        addRenderableWidget(Button.builder(tr("close"),b->onClose()).bounds(x+232,y+H-24,65,18).build());
    }
    private void field(String key,int dx,int dy,int w){
        EditBox e=new EditBox(font,x+dx,y+dy,w,19,tr(key));
        e.setMaxLength(20);e.setValue(editValue(key));e.setEditable(data.getBoolean("editable"));
        e.setTooltip(Tooltip.create(Component.translatable("ied.help."+key)));
        e.setTextColor(0xffc5f5dc);fields.put(key,e);addRenderableWidget(e);
    }
    private String editValue(String key){
        double value=data.getDouble(key);
        return passive()&&"value".equals(key)&&Double.isFinite(value)
            ?java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString():Double.toString(value);
    }
    private void updateFields(){
        if(!source())return;
        boolean editable=data.getBoolean("editable");
        mode.active=editable;power.active=editable;
        fields.get("hz").setEditable(ac&&editable);fields.get("phase").setEditable(ac&&editable);
        fields.get("hz").setTextColor(ac?0xffc5f5dc:0xff777777);fields.get("phase").setTextColor(ac?0xffc5f5dc:0xff777777);
    }
    private void reset(){
        fields.forEach((k,e)->e.setValue(editValue(k)));
        ac=data.getBoolean("ac");enabled=data.getBoolean("enabled");
        if(source()){mode.setMessage(Component.literal(ac?"AC / CA":"DC / CC"));power.setMessage(tr(enabled?"output_on":"output_off"));updateFields();}
        error="";
    }
    private void apply(){
        try{
            CompoundTag t=new CompoundTag();
            for(var e:fields.entrySet()){double v=Double.parseDouble(e.getValue().getValue().replace(',','.'));if(!Double.isFinite(v))throw new IllegalArgumentException();t.putDouble(e.getKey(),v);}
            t.putBoolean("ac",ac);t.putBoolean("enabled",enabled);
            if(source())new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(enabled,ac?0:t.getDouble("volts"),ac?t.getDouble("volts"):0,ac?t.getDouble("hz"):0,ac?t.getDouble("phase"):0,t.getDouble("resistance"),t.getDouble("trip"));
            if(resistor()&&(data.getBoolean("failed")||t.getDouble("resistance")<data.getDouble("minR")||t.getDouble("resistance")>data.getDouble("maxR")))throw new IllegalArgumentException();
            if(passive()&&(t.getDouble("value")<1e-6||t.getDouble("value")>10||t.getDouble("resistance")<0.001||t.getDouble("resistance")>1000))throw new IllegalArgumentException();
            LabNetwork.request(pos,true,t);error="";
        }catch(IllegalArgumentException e){error=tr("invalid").getString();}
    }
    @Override public void tick(){super.tick();sinceReply++;if(++ticks%20==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public boolean isPauseScreen(){return false;}
    private void label(GuiGraphics g,String key,int dx,int dy){g.drawString(font,tr(key),x+dx,y+dy,MUTED,false);}
    private String num(String key,String suffix){return (!(recorder()||data.getBoolean("luminaire"))||sinceReply<=100)&&!data.getBoolean("numericalSuspended")&&!data.getBoolean("rangeExceeded")&&data.getBoolean("measured")&&data.contains(key,99)?EngineeringDisplay.quantity(data.getDouble(key),suffix):"--";}
    private void row(GuiGraphics g,int dy,String left,String right){g.drawString(font,left,x+12,y+dy,TEXT,false);g.drawString(font,right,x+160,y+dy,TEXT,false);}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);
        g.fill(x-2,y-2,x+W+2,y+H+2,0xff52656d);
        int body=resistor()?0xff313b3e:source()?0xff2d4035:scope()?0xff24352e:ammeter()?0xff3e4140:passive()?0xff3f3933:0xff2d353c;
        g.fill(x,y,x+W,y+H,body);
        g.fill(x,y,x+W,y+24,0xff414d50);
        g.fill(x+2,y+2,x+W-2,y+3,0xff81908d);
        for(int a:new int[]{3,W-6})for(int b:new int[]{3,H-6}){g.fill(x+a,y+b,x+a+3,y+b+3,0xffb7b2a4);g.fill(x+a+1,y+b+1,x+a+2,y+b+2,0xff2a3338);}
        g.fill(x,y+23,x+W,y+24,ACCENT);
        String state=recorder()&&sinceReply>100?"STALE":data.getBoolean("numericalSuspended")?"SOLVER SUSPENDED":data.getString("state");int stateColor=state.equals("ON")?ACCENT:state.equals("FAILED")||state.equals("OVERHEAT")||state.equals("GLOWING")||state.equals("TRIPPED")||state.equals("LOW_SAMPLE_RATE")||state.equals("OVERRANGE")||state.equals("SOLVER SUSPENDED")?0xffff9275:0xffe4c77d;
        g.drawString(font,font.plainSubstrByWidth(title.getString(),Math.max(10,W-27-font.width(state))),x+10,y+8,TEXT,false);
        g.drawString(font,state,x+W-9-font.width(state),y+8,stateColor,false);
        if(source()){
            label(g,ac?"vrms_label":"vdc_label",12,57);label(g,"hz",111,57);label(g,"phase",210,57);
            label(g,"resistance",12,92);label(g,"trip",160,92);
            g.fill(x+10,y+158,x+300,y+199,0xff102027);
            row(g,163,"V RMS  "+num("vrms","V"),"I RMS  "+num("irms","A"));
            row(g,175,"P  "+num("watts","W"),"S  "+num("va","VA"));
            row(g,187,"PF  "+num("pf",""),String.format(Locale.ROOT,"dt %.4f ms",data.getDouble("dt")*1000));
        }else if(data.getBoolean("luminaire")){
            boolean valid=sinceReply<=100&&!data.getBoolean("numericalSuspended")&&!data.getBoolean("failed");
            int light=valid?data.getInt("light"):0;
            g.fill(x+10,y+31,x+300,y+86,0xff102027);
            g.drawString(font,tr("urban_light_level"),x+16,y+37,MUTED,false);
            g.drawString(font,light+" / "+data.getInt("maximumLight"),x+16,y+50,ACCENT,false);
            for(int i=0;i<15;i++)g.fill(x+16+i*18,y+66,x+32+i*18,y+77,i<light?0xffefcb78:0xff32414a);
            row(g,98,"V RMS "+num("vrms","V"),"I RMS "+num("irms","A"));
            row(g,113,"P "+num("watts","W"),"Rated "+fmt(data.getDouble("ratedP"))+" W");
            row(g,128,"T "+fmt(data.getDouble("temperature"))+" C",data.getInt("kelvin")+" K");
            row(g,143,"E "+fmt(data.getDouble("energy"))+" J","Vn "+fmt(data.getDouble("ratedV"))+" V");
            g.drawString(font,tr("urban_fixed_load"),x+12,y+165,MUTED,false);
            g.drawString(font,tr("urban_control_external"),x+12,y+180,MUTED,false);
        }else if(resistor()){
            g.drawString(font,"Set resistance (ohm)  |  "+data.getString("material"),x+12,y+34,MUTED,false);
            g.drawString(font,"Range "+fmt(data.getDouble("minR"))+" - "+fmt(data.getDouble("maxR"))+" ohm",x+12,y+76,MUTED,false);
            g.fill(x+10,y+90,x+300,y+194,0xff102027);
            row(g,97,"V RMS "+num("vrms","V"),"I RMS "+num("irms","A"));
            row(g,110,"P "+num("watts","W"),"Rated "+fmt(data.getDouble("ratedP"))+" W");
            row(g,123,"R "+(data.getBoolean("failed")?"OPEN":fmt(data.getDouble("actualR"))+" ohm"),"T "+fmt(data.getDouble("temperature"))+" C");
            row(g,136,"Thermal "+fmt(data.getDouble("thermalJ"))+" J","Total "+fmt(data.getDouble("energy"))+" J");
            row(g,149,"Max "+fmt(data.getDouble("ratedV"))+" V",fmt(data.getDouble("ratedI"))+" A");
            g.drawString(font,"Temperature / failure threshold",x+12,y+163,MUTED,false);
            g.fill(x+12,y+175,x+297,y+182,0xff36464a);
            double ratio=Math.max(0,Math.min(1,(data.getDouble("temperature")-20)/Math.max(1,data.getDouble("failureC")-20)));
            g.fill(x+12,y+175,x+12+(int)(285*ratio),y+182,ratio>.8?0xffef7159:ratio>.5?0xffe6b56c:ACCENT);
            g.drawString(font,"Damage "+fmt(data.getDouble("damage")*100)+"%"+(data.getBoolean("failed")?"  |  REPLACE":"") ,x+12,y+185,MUTED,false);
        }else if(passive()){
            label(g,"industrial_capacitor".equals(kind)?"capacitance":"inductance",12,54);label(g,"resistance",160,54);
            label(g,"deenergize",12,35);
            g.fill(x+10,y+124,x+300,y+198,0xff102027);
            row(g,132,"V RMS  "+num("vrms","V"),"I RMS  "+num("irms","A"));
            row(g,146,"P  "+num("watts","W"),"S  "+num("va","VA"));
            row(g,160,"PF  "+num("pf",""),String.format(Locale.ROOT,"E = %.4f J",data.getDouble("energy")));
            row(g,174,String.format(Locale.ROOT,"%s %.4f", "industrial_capacitor".equals(kind)?"Vc (V)":"IL (A)",data.getDouble("stored")),"");
        }else if(quality()&&qualityTab){
            drawQuality(g);
        }else if(recorder()&&eventsTab){
            drawEvents(g);
        }else if(scope()){
            if(recorder())g.drawString(font,Component.translatable(quality()?"ied.ui.quality_range":"ied.ui.experimental_range"),x+12,y+30,MUTED,false);
            else label(g,"parallel",12,30);
            drawTrace(g);
            row(g,159,"V RMS  "+num("vrms","V"),"V DC  "+num("vdc","V"));
            row(g,173,"f  "+frequency(),String.format(Locale.ROOT,"dt %.4f ms",data.getDouble("dt")*1000));
        }else{
            label(g,ammeter()?"series":"parallel",12,32);
            g.fill(x+10,y+48,x+300,y+108,0xff081b17);
            String val=num(ammeter()?"irms":"vrms",ammeter()?"A RMS":"V RMS");
            g.pose().pushPose();g.pose().translate(x+20,y+65,0);g.pose().scale(2,2,1);g.drawString(font,val,0,0,ACCENT,false);g.pose().popPose();
            row(g,121, (ammeter()?"I DC  ":"V DC  ")+num(ammeter()?"idc":"vdc",ammeter()?"A":"V"),"f  "+frequency());
            row(g,137,(ammeter()?"I inst  ":"V inst  ")+num(ammeter()?"instantI":"instantV",ammeter()?"A":"V"),"");
            label(g,ammeter()?"shunt":"input_impedance",12,160);
        }
        if(!error.isEmpty())g.drawString(font,error,x+12,y+204,0xffff9275,false);
        super.render(g,mx,my,pt);
    }
    private static String fmt(double v){return String.format(Locale.ROOT,"%.2f",v);}
    private String frequency(){double f=data.getDouble("frequency");return (!(recorder()||data.getBoolean("luminaire"))||sinceReply<=100)&&!data.getBoolean("numericalSuspended")&&data.getBoolean("measured")&&Double.isFinite(f)&&f>0?String.format(Locale.ROOT,"%.2f Hz",f):"-- Hz";}
    private void drawQuality(GuiGraphics g){
        g.fill(x+10,y+30,x+300,y+190,0xff102027);
        g.drawString(font,tr("quality_note"),x+15,y+36,MUTED,false);
        var history=data.getCompound("qualityHistory");var rows=history.getList("windows",10);
        g.drawString(font,tr("quality_count").getString()+": "+history.getLong("count"),x+15,y+50,TEXT,false);
        if(rows.isEmpty()){g.drawString(font,tr("quality_empty"),x+15,y+78,MUTED,false);return;}
        double min=Double.POSITIVE_INFINITY,max=0;
        for(int i=0;i<rows.size();i++){double rms=rows.getCompound(i).getDouble("rms");min=Math.min(min,rms);max=Math.max(max,rms);}
        String span=tr("quality_span").getString()+": "+EngineeringDisplay.quantity(min,"V")+" / "+EngineeringDisplay.quantity(max,"V");
        g.drawString(font,font.plainSubstrByWidth(span,270),x+15,y+64,TEXT,false);
        for(int j=0;j<Math.min(6,rows.size());j++){
            var w=rows.getCompound(rows.size()-1-j);int yy=y+79+j*17;
            g.fill(x+14,yy-2,x+296,yy+12,j%2==0?0xff1c3035:0xff17292d);
            g.drawString(font,"#"+w.getLong("sequence"),x+19,yy,MUTED,false);
            g.drawString(font,EngineeringDisplay.quantity(w.getDouble("rms"),"V RMS"),x+81,yy,ACCENT,false);
            g.drawString(font,w.contains("hz",99)?EngineeringDisplay.quantity(w.getDouble("hz"),"Hz"):"-- Hz",x+219,yy,TEXT,false);
        }
    }
    private void drawEvents(GuiGraphics g){
        g.fill(x+10,y+30,x+300,y+190,0xff102027);
        g.drawString(font,tr("event_log_note"),x+15,y+36,MUTED,false);
        g.drawString(font,tr("event_count").getString()+": "+data.getLong("eventCount"),x+15,y+50,TEXT,false);
        var events=data.getList("events",10);
        if(events.isEmpty())g.drawString(font,tr("events_empty"),x+15,y+78,MUTED,false);
        for(int j=0;j<Math.min(7,events.size());j++){
            var event=events.getCompound(events.size()-1-j);String state=event.getString("state");
            int yy=y+65+j*17;
            g.fill(x+14,yy-2,x+296,yy+12,j%2==0?0xff1c3035:0xff17292d);
            g.drawString(font,"#"+event.getLong("sequence"),x+19,yy,TEXT,false);
            String key=switch(state){case "ON"->"event_valid";case "OVERRANGE"->"event_overrange";default->"event_gap";};
            g.drawString(font,tr(key),x+104,yy,state.equals("ON")?ACCENT:0xffe4c77d,false);
        }
    }
    private void drawTrace(GuiGraphics g){
        int l=x+12,t=y+45,w=286,h=104;
        g.fill(l,t,l+w,t+h,0xff071b18);
        for(int i=0;i<=8;i++)g.fill(l+i*(w-1)/8,t,l+i*(w-1)/8+1,t+h,0xff23473d);
        for(int i=0;i<=4;i++)g.fill(l,t+i*(h-1)/4,l+w,t+i*(h-1)/4+1,0xff23473d);
        g.fill(l,t+h/2,l+w,t+h/2+1,0xff487468);
        int[] q=data.getIntArray("trace");
        if(sinceReply>100||data.getBoolean("numericalSuspended")||!data.getBoolean("measured")||q.length<2){
            String key=sinceReply>100?"ied.ui.stale_trace":data.getBoolean("numericalSuspended")?"ied.ui.suspended_trace":"OVERRANGE".equals(data.getString("state"))?"ied.ui.overrange_trace":"ied.ui.pending_trace";
            var message=Component.translatable(key);
            g.drawCenteredString(font,message,l+w/2,t+h/2-4,MUTED);
            return;
        }
        double peak=1e-6;for(int bits:q){float v=Float.intBitsToFloat(bits);if(Float.isFinite(v))peak=Math.max(peak,Math.abs(v));}
        int px=l,py=t+h/2;
        for(int j=0;j<q.length;j++){
            float v=Float.intBitsToFloat(q[j]);if(!Float.isFinite(v))continue;
            int nx=l+j*(w-2)/(q.length-1),ny=t+h/2-(int)(v/peak*(h/2-4));
            if(j>0)line(g,px,py,nx,ny,ACCENT);px=nx;py=ny;
        }
        g.drawString(font,"±"+EngineeringDisplay.quantity(peak,"V")+" | "+String.format(Locale.ROOT,"%.2f ms",(q.length-1)*data.getDouble("dt")*1000),l+5,t+4,TEXT,false);
    }
    private static void line(GuiGraphics g,int x0,int y0,int x1,int y1,int color){
        int dx=Math.abs(x1-x0),dy=-Math.abs(y1-y0),sx=x0<x1?1:-1,sy=y0<y1?1:-1,e=dx+dy;
        while(true){g.fill(x0,y0,x0+1,y0+1,color);if(x0==x1&&y0==y1)break;int z=2*e;if(z>=dy){e+=dy;x0+=sx;}if(z<=dx){e+=dx;y0+=sy;}}
    }
}
