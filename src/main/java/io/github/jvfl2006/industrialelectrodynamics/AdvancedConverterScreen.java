package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;
/** Dedicated industrial operator view. Setpoints and measured values are separate. */
final class AdvancedConverterScreen extends Screen {
    private static final int W=356,H=236,FG=0xffdce8ed,MUTED=0xff9badb7,OK=0xff8edab1,BAD=0xffff9985;
    private static final int[] TAB_COLORS={0xff9cdeb1,0xff80c3e8,0xffe3c478,0xff9eaaff,0xffb6a8ed,0xffff9985,0xffe5a35f};
    private final BlockPos pos;private CompoundTag data;private int x,y,tab,ticks;private EditBox volts,hz;private Button sequence,apply,stop,reset;private boolean reverse,regulated;private String error="";
    private AdvancedConverterScreen(BlockPos p,CompoundTag d){super(Component.translatable("block.industrialelectrodynamics."+d.getString("device")));pos=p;data=d;reverse=d.getBoolean("reverse");regulated=d.getBoolean("regulated");}
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new AdvancedConverterScreen(m.pos(),m.data()));else if(mc.screen instanceof AdvancedConverterScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.visibility();}}
    boolean graphicalFixtureReady(){return NativePreviewPolicy.clientSmokeEnabled()&&data.getBoolean("extendedLab")&&!data.getBoolean("enabled");}
    void graphicalFixtureTab(int selected){
        if(!NativePreviewPolicy.clientSmokeEnabled()||selected<0||selected>=TAB_COLORS.length)throw new IllegalArgumentException("fixture tab");
        tab=selected;visibility();
    }
    private static Component tr(String key){return Component.translatable("ied.converter.ui."+key);}
    private Button button(String label,int dx,int dy,int w,Runnable r){return addRenderableWidget(Button.builder(Component.literal(label),b->r.run()).bounds(x+dx,y+dy,w,18).build());}
    private EditBox field(String label,double value,int dx){var f=new EditBox(font,x+dx,y+152,101,18,Component.literal(label));f.setValue(Double.toString(value));f.setMaxLength(12);return addRenderableWidget(f);}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;String[] tabs={"main","input","link","output","control","trip","heat"};
        for(int j=0;j<tabs.length;j++){int t=j;button(tr(tabs[j]).getString(),5+j*49,26,48,()->{tab=t;visibility();});}
        volts=field("Voltage V",data.getString("mode").equals("RECTIFY")?data.getDouble("dcTarget"):data.getDouble("volts"),8);hz=field("Frequency Hz",data.getDouble("hz"),119);
        sequence=button(data.getString("mode").equals("RECTIFY")?(regulated?"Regulated":"Passive"):reverse?"ACB":"ABC",230,152,115,()->{if(data.getString("mode").equals("RECTIFY")){regulated=!regulated;sequence.setMessage(Component.literal(regulated?"Regulated":"Passive"));}else{reverse=!reverse;sequence.setMessage(Component.literal(reverse?"ACB":"ABC"));}});
        apply=button("Enable / Apply",8,182,118,()->send(true));stop=button(tr("stop").getString(),131,182,88,()->{var t=new CompoundTag();t.putBoolean("stop",true);LabNetwork.request(pos,true,t);error="";});reset=button("Reset fault",224,182,121,()->{var t=new CompoundTag();t.putBoolean("reset",true);LabNetwork.request(pos,true,t);});
        button("Close",278,210,67,()->onClose());visibility();
    }
    private void visibility(){if(volts==null)return;boolean edit=data.getBoolean("editable"),control=tab==4,ac=!data.getString("mode").equals("RECTIFY");volts.setVisible(control);hz.setVisible(control&&ac);volts.setEditable(edit);hz.setEditable(edit);sequence.visible=control&&(!ac||data.getInt("phases")==3);apply.visible=stop.visible=control;reset.visible=tab==5;sequence.active=apply.active=stop.active=reset.active=edit;}
    private void send(boolean enabled){try{var t=new CompoundTag();boolean rect=data.getString("mode").equals("RECTIFY");t.putDouble("volts",rect?data.getDouble("volts"):Double.parseDouble(volts.getValue()));t.putDouble("dcTarget",rect?Double.parseDouble(volts.getValue()):data.getDouble("dcTarget"));t.putBoolean("regulated",rect&&(enabled?regulated:data.getBoolean("regulated")));t.putDouble("hz",Double.parseDouble(hz.getValue()));t.putBoolean("reverse",reverse);t.putBoolean("enabled",enabled);LabNetwork.request(pos,true,t);error="";}catch(IllegalArgumentException ex){error="Invalid setpoint";}}
    private String n(String key){return data.contains(key,99)&&Double.isFinite(data.getDouble(key))?String.format(Locale.ROOT,"%.2f",data.getDouble(key)):"--";}
    private String q(String key,String unit){
        return data.contains(key,99)?EngineeringDisplay.quantity(data.getDouble(key),unit):"-- "+unit;
    }
    private String measured(String key,String unit){
        return !data.getBoolean("numericalSuspended")&&data.getBoolean("measured")?q(key,unit):"-- "+unit;
    }
    private void line(GuiGraphics g,String s,int dy,int color){g.drawString(font,font.plainSubstrByWidth(s,W-16),x+8,y+dy,color,false);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x,y,x+W,y+H,0xff26333c);g.fill(x,y,x+W,y+22,0xff46545c);line(g,font.plainSubstrByWidth(title.getString(),W-20),7,FG);
        line(g,data.getBoolean("numericalSuspended")?"SOLVER SUSPENDED":data.getString("faultCode").isEmpty()?data.getString("status"):data.getString("faultCode"),50,data.getString("faultCode").isEmpty()&&!data.getBoolean("numericalSuspended")?OK:BAD);
        switch(tab){
            case 0->{line(g,"Rated AC line "+q("acRating","V")+" / DC "+q("dcRating","V"),72,FG);line(g,q("watts","W")+" / "+q("amps","A"),90,FG);line(g,"Input "+measured("inputW","W")+" / output "+measured("outputW","W"),110,OK);line(g,"Temperature "+n("temperature")+" C",130,FG);}
            case 1->{line(g,"Measured "+measured("inV","V RMS")+" / "+measured("inA","A RMS"),72,FG);line(g,"Input frequency "+measured("inputHz","Hz"),90,FG);line(g,"Total accepted/drawn "+measured("inputW","W"),110,OK);line(g,"Input ledger "+q("inputJ","J"),128,FG);if(data.getInt("pulses")==12){line(g,"Secondary 2: "+measured("secondV","V")+" / "+measured("secondHz","Hz"),146,FG);line(g,"Relative phase "+n("phaseShift")+" deg (target +/-30)",164,MUTED);line(g,"Two isolated secondaries, each rated "+q("secondaryRating","V L-L"),182,MUTED);}}
            case 2->{line(g,"Rectified/DC input "+(data.getBoolean("numericalSuspended")?"-- V":q("bus","V"))+" (instantaneous)",72,FG);line(g,"Link "+q("storedJ","J")+" / "+q("capacityJ","J"),91,OK);line(g,"Unresolved reserve "+q("unresolvedJ","J"),110,FG);line(g,"Averaged energy link; passive rectifier is unsmoothed.",128,MUTED);if(data.getInt("pulses")==12)line(g,"Two actual six-pulse bridges in series; phase shift external.",146,MUTED);}
            case 3->{line(g,"Measured "+measured("outV","V RMS")+" / "+measured("outA","A RMS"),72,FG);line(g,"Output frequency "+measured("outputHz","Hz"),91,FG);line(g,"Signed output "+measured("outputW","W"),110,OK);line(g,"Output ledger "+q("outputJ","J"),128,FG);}
            case 4->{line(g,data.getString("mode").equals("RECTIFY")?"Passive bridge or regulated DC output; disable before mode change.":"AC voltage means line-line RMS (single phase terminal pair).",72,MUTED);line(g,"Maximum "+q("acRating","V")+", 1-400 Hz",91,FG);line(g,data.getString("mode").equals("RECTIFY")?"DC target V                 Rectifier mode":"Line RMS V             Output Hz",140,MUTED);}
            case 5->{line(g,"Latched fault: "+data.getString("faultCode"),72,BAD);line(g,"Voltage, current, power and temperature protection",91,FG);line(g,"Reset only when cool; output remains disabled.",110,MUTED);}
            case 6->{line(g,"Temperature "+n("temperature")+" C / trip 120 C",72,FG);line(g,"Cumulative losses "+q("lossJ","J"),91,FG);line(g,"Input "+q("inputJ","J"),110,FG);line(g,"Output "+q("outputJ","J"),128,FG);}
        }
        if(!error.isEmpty())line(g,error,204,BAD);super.render(g,mx,my,pt);
        for(int j=0;j<TAB_COLORS.length;j++){int left=x+5+j*49;g.fill(left,y+44,left+48,y+46,j==tab?TAB_COLORS[j]:0xff465358);}
    }
}
