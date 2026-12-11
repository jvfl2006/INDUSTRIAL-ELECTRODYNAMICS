package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;
final class AcGeneratorScreen extends Screen {
    private static final int W=330,H=226,FG=0xffdce8ed,MUTED=0xffa0b7c0,OK=0xff8edab1,BAD=0xffff9985;
    private static final int[] TAB_COLORS={0xff8edab1,0xffcf8b50,0xff80c3e8,0xffa8a4e4,0xffff9985,0xffe3c478,0xff8bcddd};
    private final BlockPos pos;private CompoundTag data;private int x,y,ticks,tab,sinceReply;private EditBox volts,amps,temp;private int poles;private Button pole,apply,stop,reset;
    private String error="";
    private AcGeneratorScreen(BlockPos p,CompoundTag d){super(Component.literal(t("title")+d.getString("connection")));pos=p;data=d;poles=d.getInt("poles");}
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new AcGeneratorScreen(m.pos(),m.data()));else if(mc.screen instanceof AcGeneratorScreen s&&s.pos.equals(m.pos())) {s.data=m.data();s.sinceReply=0;s.visibility();}}
    private static String t(String key,Object... args){return Component.translatable("ied.generator.ui."+key,args).getString();}
    private boolean fresh(){return sinceReply<=100;}
    private Button button(String label,int dx,int dy,int w,Runnable r){return addRenderableWidget(Button.builder(Component.literal(label),b->r.run()).bounds(x+dx,y+dy,w,18).build());}
    private EditBox field(String label,double value,int dx){var f=new EditBox(font,x+dx,y+146,94,18,Component.literal(label));f.setValue(Double.toString(value));f.setMaxLength(32);return addRenderableWidget(f);}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;String[] tabs={t("summary"),t("field"),t("output"),t("sync"),t("protect"),t("ledger"),t("diagnostic")};
        for(int j=0;j<tabs.length;j++){int t=j;button(tabs[j],5+j*46,24,45,()->{tab=t;visibility();});}
        volts=field(t("voltage_limit"),data.getDouble("voltageLimit"),8);amps=field(t("current_limit"),data.getDouble("currentLimit"),115);temp=field(t("temperature_limit"),data.getDouble("temperatureLimit"),224);
        pole=button(t("poles")+poles,126,174,90,()->{int[] options={2,4,6,8,12};for(int j=0;j<options.length;j++)if(poles==options[j]){poles=options[(j+1)%options.length];break;}pole.setMessage(Component.literal(t("poles")+poles));});
        apply=button(t("apply"),8,174,112,()->send(true));stop=button(t("disable"),8,202,90,()->send(false));reset=button(t("reset"),220,174,100,()->{var t=new CompoundTag();t.putBoolean("reset",true);LabNetwork.request(pos,true,t);});
        button(t("close"),255,202,65,()->onClose());visibility();
    }
    private void visibility(){if(volts==null)return;boolean edit=fresh()&&data.getBoolean("editable")&&!data.getBoolean("numericalSuspended"),show=tab==2||tab==4;volts.setVisible(show);amps.setVisible(show);temp.setVisible(show);volts.setEditable(edit);amps.setEditable(edit);temp.setEditable(edit);pole.visible=apply.visible=reset.visible=show;stop.visible=true;pole.active=apply.active=reset.active=edit;stop.active=fresh()&&data.getBoolean("editable");}
    private void send(boolean enabled){if(!fresh()||!data.getBoolean("editable")||enabled&&data.getBoolean("numericalSuspended"))return;try{var t=new CompoundTag();t.putInt("poles",enabled?poles:data.getInt("poles"));t.putDouble("voltageLimit",enabled?Double.parseDouble(volts.getValue().replace(',','.')):data.getDouble("voltageLimit"));t.putDouble("currentLimit",enabled?Double.parseDouble(amps.getValue().replace(',','.')):data.getDouble("currentLimit"));t.putDouble("temperatureLimit",enabled?Double.parseDouble(temp.getValue().replace(',','.')):data.getDouble("temperatureLimit"));t.putBoolean("enabled",enabled);LabNetwork.request(pos,true,t);error="";}catch(IllegalArgumentException ex){error=t("invalid");}}
    private String n(String k){return fresh()&&!data.getBoolean("numericalSuspended")&&data.contains(k,99)&&Double.isFinite(data.getDouble(k))?String.format(Locale.ROOT,"%.2f",data.getDouble(k)):"--";}
    private void line(GuiGraphics g,String s,int dy,int color){g.drawString(font,font.plainSubstrByWidth(s,W-16),x+8,y+dy,color,false);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(++sinceReply==101)visibility();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x,y,x+W,y+H,0xff26333c);g.fill(x,y,x+W,y+21,0xff46545c);line(g,title.getString(),7,FG);
        line(g,!fresh()?t("stale"):data.getBoolean("numericalSuspended")?t("suspended"):data.getBoolean("active")?t("active"):data.getString("fault").isEmpty()?t("off"):data.getString("fault"),48,fresh()&&data.getBoolean("active")&&!data.getBoolean("numericalSuspended")?OK:BAD);
        if(fresh())switch(tab){
        case 0->{line(g,n("rpm")+" RPM / "+n("hz")+t("calculated"),68,FG);for(int j=0;j<data.getInt("phases");j++)line(g,t("winding")+(char)('A'+j)+": "+n("v"+j)+" V rms / "+n("i"+j)+" A / "+n("w"+j)+" W",88+j*15,OK);line(g,t("torque")+n("meanReactionTorque")+" N m avg / "+n("temperature")+" C",143,FG);}
        case 1->{line(g,t("field_effective")+n("field"),70,FG);line(g,t("resistance")+n("resistance")+" ohm",89,FG);line(g,t("field_note"),110,MUTED);}
        case 2,4->{var trip=data.getCompound("tripSample");
            line(g,t("temperature")+n("temperature")+" C / "+n("temperatureLimit")+" C",63,FG);
            if(tab==4&&trip.contains("peakV",99)){
                line(g,String.format(Locale.ROOT,"%s: %.1f Vpk / %.1f Apk",trip.getString("reason"),trip.getDouble("peakV"),trip.getDouble("peakA")),78,BAD);
                line(g,String.format(Locale.ROOT,t("trip_rpm"),trip.getDouble("rpm"),trip.getDouble("limitV")),92,MUTED);
                line(g,String.format(Locale.ROOT,"EMF %.1f Vpk / T %.1f C",trip.getDouble("emf"),trip.getDouble("temperature")),105,MUTED);
            }else{
                line(g,t("oc")+n("openCircuitRms")+" V RMS",78,FG);
                line(g,t("pole_note"),105,MUTED);
            }
            line(g,t("applied")+n("voltageLimit")+" V / "+n("currentLimit")+" A RMS",119,MUTED);line(g,t("voltage_limit"),134,MUTED);g.drawString(font,t("current_limit"),x+115,y+134,MUTED,false);g.drawString(font,t("temperature_limit"),x+224,y+134,MUTED,false);}
        case 3->{line(g,t("sequence")+data.getString("sequence")+t("shaft_angle")+n("angle")+" deg",70,FG);line(g,t("calculated_label")+n("hz")+t("measured_label")+n("measuredHz0")+" Hz",90,FG);line(g,t("sync_note"),110,MUTED);}
        case 6->{line(g,t("diag_speed")+n("rpm")+" / "+n("virtualRpm")+" RPM",64,FG);line(g,t("torque")+n("reactionTorque")+" N m / J="+n("inertia")+" kg m2",78,FG);line(g,t("peak_v")+n("peakVoltage")+" V / "+t("peak_a")+n("peakCurrent")+" A",92,OK);line(g,t("diag_emf")+n("emf0")+" V / "+n("effectiveCurrentLimit0")+" A",106,FG);line(g,t("field_effective")+n("field")+" / "+n("temperature")+" C",120,FG);line(g,t("diag_kinetic")+n("rotorEnergyJ")+" J",134,FG);line(g,t("diag_step")+n("stepSeconds")+" s",148,MUTED);var trip=data.getCompound("tripSample");line(g,t("diag_trip")+(trip.isEmpty()?"--":trip.getString("reason")+" "+trip.getDouble("peakV")+" V / "+trip.getDouble("peakA")+" A"),162,BAD);var thermal=data.getCompound("thermalTripSample");if(!thermal.isEmpty())line(g,t("temperature")+thermal.getDouble("temperatureAfter")+" C / "+thermal.getString("origin"),176,BAD);}
        case 5->{line(g,t("shaft_work")+n("mechanicalJ")+" J",70,FG);line(g,t("export")+n("electricalJ")+" J",89,FG);line(g,t("loss")+n("lossJ")+" J",108,FG);line(g,t("reaction")+n("reactionTorque")+" N m",127,OK);line(g,t("unresolved")+n("unresolvedJ")+" J",146,MUTED);line(g,"L: "+n("armatureInductance")+" H / "+n("armatureStoredJ")+" J",162,FG);line(g,"Numerical: "+n("armatureDampingJ")+" J",177,MUTED);}
        }
        if(!error.isEmpty())line(g,error,194,BAD);super.render(g,mx,my,pt);
        for(int j=0;j<TAB_COLORS.length;j++){
            int left=x+5+j*46;
            g.fill(left,y+42,left+45,y+44,j==tab?TAB_COLORS[j]:0xff46545c);
        }
    }
    void graphicalFixtureTab(int selected){if(!NativePreviewPolicy.clientSmokeEnabled())throw new IllegalStateException("fixture only");tab=selected;visibility();}
}
