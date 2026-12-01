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

final class ConverterScreen extends Screen {
    private static final int W=320,H=257;
    private final BlockPos pos;private CompoundTag data;private int x,y,ticks;private Button reset,apply,sequence;private EditBox volts,hz;private boolean reverse;
    ConverterScreen(BlockPos p,CompoundTag n){super(Component.translatable("block.industrialelectrodynamics."+n.getString("device")));pos=p;data=n;reverse=n.getBoolean("reverse");}
    static void receive(LabNetwork.Panel m){
        var mc=Minecraft.getInstance();
        if(m.open())mc.setScreen(new ConverterScreen(m.pos(),m.data()));
        else if(mc.screen instanceof ConverterScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.refresh();}
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;
        if(data.getBoolean("inverter")){
            volts=new EditBox(font,x+12,y+196,75,18,Component.literal("RMS volts"));volts.setValue(Double.toString(data.getDouble("volts")));addRenderableWidget(volts);
            hz=new EditBox(font,x+93,y+196,65,18,Component.literal("Hz"));hz.setValue(Double.toString(data.getDouble("hz")));addRenderableWidget(hz);
            if(data.getInt("phases")==3)sequence=addRenderableWidget(Button.builder(Component.literal(reverse?"ACB":"ABC"),b->{reverse=!reverse;b.setMessage(Component.literal(reverse?"ACB":"ABC"));}).bounds(x+166,y+196,58,18).build());
            apply=addRenderableWidget(Button.builder(Component.literal(data.getBoolean("enabled")?"Disable":"Enable"),b->send()).bounds(x+230,y+196,78,18).build());
        }
        reset=addRenderableWidget(Button.builder(Component.literal("Reset fault"),b->{var n=new CompoundTag();n.putBoolean("reset",true);LabNetwork.request(pos,true,n);}).bounds(x+12,y+226,100,20).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+230,y+226,78,20).build());refresh();
    }
    private void refresh(){boolean edit=data.getBoolean("editable");if(reset!=null)reset.active=edit&&data.getBoolean("fault")&&data.getDouble("heat")<25;if(apply!=null){apply.active=edit&&!data.getBoolean("fault");apply.setMessage(Component.literal(data.getBoolean("enabled")?"Disable":"Enable"));volts.setEditable(edit);hz.setEditable(edit);if(sequence!=null)sequence.active=edit;}}
    private void send(){try{var n=new CompoundTag();n.putDouble("volts",Double.parseDouble(volts.getValue().replace(',','.')));n.putDouble("hz",Double.parseDouble(hz.getValue().replace(',','.')));n.putBoolean("reverse",reverse);n.putBoolean("enabled",!data.getBoolean("enabled"));LabNetwork.request(pos,true,n);}catch(NumberFormatException ignored){Minecraft.getInstance().player.displayClientMessage(Component.literal("Invalid number: enter voltage in V and frequency in Hz."),false);}}
    private void text(GuiGraphics g,String s,int a,int b,int col){g.drawString(font,s,x+a,y+b,col,false);}
    private String val(String key,String unit){return data.getBoolean("measured")?String.format(Locale.ROOT,"%.2f %s",data.getDouble(key),unit):"--";}
    private String currents(String key){if(!data.getBoolean("acCurrentMeasured"))return "--";StringBuilder s=new StringBuilder();for(int j=0;j<data.getInt("phases");j++){if(j>0)s.append(" / ");s.append(String.format(Locale.ROOT,"%.2f",data.getDouble(key+j)));}return s+" A";}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff819092);g.fill(x,y,x+W,y+H,0xff293438);g.fill(x+2,y+2,x+W-2,y+24,0xff465459);
        int green=0xffa1dfb3,muted=0xffb3c0ba,red=0xffee846e;
        text(g,title.getString(),10,8,0xfff0e9d9);
        boolean fault=data.getBoolean("fault"),formed=data.getBoolean("formed"),inv=data.getBoolean("inverter");
        text(g,!formed?"CABINET INCOMPLETE":fault?"FAULT / OUTPUT OPEN":inv?(data.getBoolean("enabled")?data.getString("startupStatus"):"INVERTER / OFF"):"PASSIVE DIODE BRIDGE",12,32,fault||!formed?red:green);
        g.fill(x+10,y+47,x+155,y+112,0xff101e23);g.fill(x+163,y+47,x+310,y+112,0xff101e23);
        text(g,inv?"AC OUTPUT / RMS":"AC INPUT / RMS",17,55,muted);text(g,"AB "+val("ab","V"),17,70,green);
        if(data.getInt("phases")==3){text(g,"BC "+val("bc","V"),17,84,green);text(g,"CA "+val("ca","V"),17,98,green);}
        text(g,inv?"DC INPUT / MEAN":"DC OUTPUT / MEAN",170,55,muted);text(g,val("vdc","V")+"  "+val("idc","A"),170,70,green);text(g,"RMS "+val("vrms","V"),170,84,green);text(g,val("watts","W"),170,98,green);
        text(g,"Loss "+val("lossW","W")+" | Input "+val("inputW","W"),12,118,muted);
        text(g,String.format(Locale.ROOT,"Heat index %.1f | Rating %.0f A",data.getDouble("heat"),data.getDouble("rating")),12,130,muted);
        g.fill(x+12,y+142,x+308,y+148,0xff111c1f);g.fill(x+12,y+142,x+12+(int)(296*Math.min(1,data.getDouble("load"))),y+148,green);
        if(inv){text(g,String.format(Locale.ROOT,"AC %.2f W | Link %.1f / %.0f J",data.getDouble("outputW"),data.getDouble("storedJ"),data.getDouble("capacityJ")),12,153,muted);text(g,"Set V RMS / Hz (phase-neutral for 3-phase)",12,184,muted);}else text(g,"Unfiltered DC - external filter capacitor optional",12,153,muted);if(fault){String code=data.getString("faultCode");text(g,code.isEmpty()?"FAULT CAUSE NOT RECORDED":code,12,164,red);if(!code.isEmpty()&&!code.contains("INVALID"))text(g,String.format(Locale.ROOT,"Measured %.4g | Limit %.4g",data.getDouble("faultMeasured"),data.getDouble("faultLimit")),12,174,muted);}else if(inv){text(g,"RMS A/B/C: "+currents("acRms"),12,164,muted);text(g,"Peak A/B/C: "+currents("acPeak"),12,174,muted);}super.render(g,mx,my,pt);
    }
}
