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
    private final BlockPos pos;private CompoundTag data;private int x,y,tab,ticks,sinceReply;private EditBox volts,hz;private Button sequence,apply,stop,reset;private boolean reverse,regulated;private String error="";
    private AdvancedConverterScreen(BlockPos p,CompoundTag d){super(Component.translatable("block.industrialelectrodynamics."+d.getString("device")));pos=p;data=d;reverse=d.getBoolean("reverse");regulated=d.getBoolean("regulated");}
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new AdvancedConverterScreen(m.pos(),m.data()));else if(mc.screen instanceof AdvancedConverterScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.sinceReply=0;s.visibility();}}
    boolean graphicalFixtureReady(){return NativePreviewPolicy.clientSmokeEnabled()&&data.getBoolean("extendedLab")&&!data.getBoolean("enabled");}
    void graphicalFixtureTab(int selected){
        if(!NativePreviewPolicy.clientSmokeEnabled()||selected<0||selected>=TAB_COLORS.length)throw new IllegalArgumentException("fixture tab");
        tab=selected;visibility();
    }
    private static Component tr(String key,Object... args){return Component.translatable("ied.converter.ui."+key,args);}
    private static String msg(String key,Object... args){return tr(key,args).getString();}
    private boolean fresh(){return sinceReply<=100;}
    private String modeLabel(){return data.getString("mode").equals("RECTIFY")?msg(regulated?"regulated":"passive"):reverse?"ACB":"ABC";}
    private Button button(String label,int dx,int dy,int w,Runnable r){return addRenderableWidget(Button.builder(Component.literal(label),b->r.run()).bounds(x+dx,y+dy,w,18).build());}
    private EditBox field(String label,double value,int dx){var f=new EditBox(font,x+dx,y+152,101,18,Component.literal(label));f.setValue(Double.toString(value));f.setMaxLength(12);return addRenderableWidget(f);}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;String[] tabs={"main","input","link","output","control","trip","heat"};
        for(int j=0;j<tabs.length;j++){int t=j;button(tr(tabs[j]).getString(),5+j*49,26,48,()->{tab=t;visibility();});}
        volts=field(msg("voltage"),data.getString("mode").equals("RECTIFY")?data.getDouble("dcTarget"):data.getDouble("volts"),8);hz=field(msg("frequency"),data.getDouble("hz"),119);
        sequence=button(modeLabel(),230,152,115,()->{if(data.getString("mode").equals("RECTIFY"))regulated=!regulated;else reverse=!reverse;sequence.setMessage(Component.literal(modeLabel()));});
        apply=button(msg("apply"),8,182,118,()->send(true));stop=button(tr("stop").getString(),8,210,88,()->{var t=new CompoundTag();t.putBoolean("stop",true);LabNetwork.request(pos,true,t);error="";});reset=button(msg("reset"),224,182,121,()->{var t=new CompoundTag();t.putBoolean("reset",true);LabNetwork.request(pos,true,t);});
        button(Component.translatable("ied.ui.close").getString(),278,210,67,()->onClose());visibility();
    }
    private void visibility(){if(volts==null)return;boolean edit=fresh()&&data.getBoolean("editable")&&!data.getBoolean("numericalSuspended"),control=tab==4,ac=!data.getString("mode").equals("RECTIFY");volts.setVisible(control);hz.setVisible(control&&ac);volts.setEditable(edit);hz.setEditable(edit);sequence.visible=control&&(!ac||data.getInt("phases")==3);apply.visible=control;stop.visible=true;reset.visible=tab==5;sequence.active=apply.active=reset.active=edit;stop.active=fresh()&&data.getBoolean("editable");}
    private void send(boolean enabled){try{var t=new CompoundTag();boolean rect=data.getString("mode").equals("RECTIFY");t.putDouble("volts",rect?data.getDouble("volts"):Double.parseDouble(volts.getValue().replace(',','.')));t.putDouble("dcTarget",rect?Double.parseDouble(volts.getValue().replace(',','.')):data.getDouble("dcTarget"));t.putBoolean("regulated",rect&&(enabled?regulated:data.getBoolean("regulated")));t.putDouble("hz",Double.parseDouble(hz.getValue().replace(',','.')));t.putBoolean("reverse",reverse);t.putBoolean("enabled",enabled);LabNetwork.request(pos,true,t);error="";}catch(IllegalArgumentException ex){error=msg("invalid");}}
    private String n(String key){return data.contains(key,99)&&Double.isFinite(data.getDouble(key))?String.format(Locale.ROOT,"%.2f",data.getDouble(key)):"--";}
    private String q(String key,String unit){
        return data.contains(key,99)?EngineeringDisplay.quantity(data.getDouble(key),unit):"-- "+unit;
    }
    private String measured(String key,String unit){
        return fresh()&&!data.getBoolean("numericalSuspended")&&data.getBoolean("measured")?q(key,unit):"-- "+unit;
    }
    private void line(GuiGraphics g,String s,int dy,int color){g.drawString(font,font.plainSubstrByWidth(s,W-16),x+8,y+dy,color,false);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();sinceReply++;if(sinceReply==101)visibility();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x,y,x+W,y+H,0xff26333c);g.fill(x,y,x+W,y+22,0xff46545c);line(g,font.plainSubstrByWidth(title.getString(),W-20),7,FG);
        line(g,!fresh()?msg("stale"):data.getBoolean("numericalSuspended")?msg("suspended"):data.getString("faultCode").isEmpty()?msg("status."+data.getString("status").replace(' ','_').toLowerCase(Locale.ROOT)):data.getString("faultCode"),50,fresh()&&data.getString("faultCode").isEmpty()&&!data.getBoolean("numericalSuspended")?OK:BAD);
        if(!fresh())line(g,msg("stale_detail"),91,MUTED);
        else switch(tab){
            case 0->{line(g,msg("rated",q("acRating","V"),q("dcRating","V")),72,FG);line(g,q("watts","W")+" / "+q("amps","A"),90,FG);line(g,msg("io",measured("inputW","W"),measured("outputW","W")),110,OK);line(g,msg("temperature",n("temperature")),130,FG);if(data.getBoolean("extendedLab"))line(g,msg("virtual_range"),150,MUTED);}
            case 1->{
                line(g,msg("measured",measured("inV","V RMS"),measured("inA","A RMS")),72,FG);
                line(g,msg("input_freq",measured("inputHz","Hz")),90,FG);
                line(g,msg("accepted",measured("inputW","W")),110,OK);
                line(g,msg("input_ledger",q("inputJ","J")),128,FG);
                if(data.getInt("pulses")==12){
                    line(g,msg("second",measured("secondV","V"),measured("secondHz","Hz")),146,FG);
                    boolean observed=!data.getBoolean("numericalSuspended")&&data.contains("phaseShiftError",99);
                    line(g,msg("phase",observed?n("phaseShift"):"--"),164,MUTED);
                    if(observed)line(g,msg("phase_alignment",n("phaseShiftError"),n("secondaryFrequencyDifference"),
                        msg(data.getBoolean("sameSequence")?"same_sequence":"different_sequence")),180,MUTED);
                    line(g,msg("secondary_rating",q("secondaryRating","V L-L")),196,MUTED);
                }
            }
            case 2->{line(g,msg("bus",data.getBoolean("numericalSuspended")?"-- V":q("bus","V")),72,FG);line(g,msg("link_energy",q("storedJ","J"),q("capacityJ","J")),91,OK);line(g,msg("unresolved",q("unresolvedJ","J")),110,FG);line(g,msg("link_note"),128,MUTED);if(data.getInt("pulses")==12)line(g,msg("bridge_note"),146,MUTED);
                double capacity=data.getDouble("capacityJ"),stored=data.getDouble("storedJ");
                double fraction=capacity>0&&Double.isFinite(stored)&&Double.isFinite(capacity)?Math.max(0,Math.min(1,stored/capacity)):0;
                g.fill(x+8,y+168,x+W-8,y+181,0xff152329);
                if(fraction>0)g.fill(x+9,y+169,x+9+(int)((W-18)*fraction),y+180,0xff4c9377);
                String percentage=String.format(Locale.ROOT,"%.0f%%",fraction*100);
                g.drawCenteredString(font,percentage,x+W/2,y+170,FG);
            }
            case 3->{line(g,msg("measured",measured("outV","V RMS"),measured("outA","A RMS")),72,FG);line(g,msg("output_freq",measured("outputHz","Hz")),91,FG);line(g,msg("signed_output",measured("outputW","W")),110,OK);line(g,msg("output_ledger",q("outputJ","J")),128,FG);}
            case 4->{boolean rect=data.getString("mode").equals("RECTIFY");line(g,msg(rect?"rect_note":"ac_note"),72,MUTED);line(g,msg("maximum",q(rect?"dcRating":"acRating","V")),91,FG);line(g,msg(rect?"dc_fields":"ac_fields"),140,MUTED);}
            case 5->{line(g,msg("latched",data.getString("faultCode").isEmpty()?msg("none"):data.getString("faultCode")),72,data.getString("faultCode").isEmpty()?OK:BAD);line(g,msg("protection_note"),91,FG);line(g,msg("reset_note"),110,MUTED);}
            case 6->{line(g,msg("temperature",n("temperature")),72,FG);line(g,msg("loss",q("lossJ","J")),91,FG);line(g,msg("input_ledger",q("inputJ","J")),110,FG);line(g,msg("output_ledger",q("outputJ","J")),128,FG);}
        }
        if(!error.isEmpty())line(g,error,204,BAD);super.render(g,mx,my,pt);
        for(int j=0;j<TAB_COLORS.length;j++){int left=x+5+j*49;g.fill(left,y+44,left+48,y+46,j==tab?TAB_COLORS[j]:0xff465358);}
    }
}
