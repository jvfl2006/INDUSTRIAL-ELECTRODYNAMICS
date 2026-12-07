package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;import net.minecraft.client.gui.GuiGraphics;import net.minecraft.client.gui.components.*;import net.minecraft.client.gui.screens.Screen;import net.minecraft.core.BlockPos;import net.minecraft.nbt.CompoundTag;import net.minecraft.network.chat.Component;import java.util.Locale;
final class GovernorScreen extends Screen{
    private final BlockPos pos;private CompoundTag data;private int x,y,ticks;private EditBox[] fields;private boolean frequency,droop;private Button mode,law;private String error="";
    GovernorScreen(BlockPos p,CompoundTag d){super(Component.literal("GOVERNOR / CLUTCH ACTUATOR"));pos=p;data=d;frequency=d.getBoolean("frequencyMode");droop=d.getBoolean("droop");}
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new GovernorScreen(m.pos(),m.data()));else if(mc.screen instanceof GovernorScreen s&&s.pos.equals(m.pos())&&s.data.getUUID("govToken").equals(m.data().getUUID("govToken")))s.data=m.data();}
    private static final String[] KEYS={"rpm","hz","poles","droopFraction","kp","ki","ramp"},LABELS={"Rotor RPM","Target Hz","Poles","Droop frac","Kp","Ki","Ramp / s"};
    private Button b(String s,int dx,int dy,int w,Runnable r){return addRenderableWidget(Button.builder(Component.literal(s),q->r.run()).bounds(x+dx,y+dy,w,18).build());}
    @Override protected void init(){x=(width-344)/2;y=(height-240)/2;boolean edit=data.getBoolean("editable");fields=new EditBox[KEYS.length];
        for(int j=0;j<fields.length;j++){var f=new EditBox(font,x+8+j%4*83,y+123+j/4*34,78,17,Component.literal(LABELS[j]));f.setValue(j==2?Integer.toString(data.getInt(KEYS[j])):Double.toString(data.getDouble(KEYS[j])));f.setMaxLength(10);f.setEditable(edit);fields[j]=addRenderableWidget(f);}
        mode=b(frequency?"Hz mode":"RPM mode",8,76,100,()->{frequency=!frequency;mode.setMessage(Component.literal(frequency?"Hz mode":"RPM mode"));});mode.active=edit;
        law=b(droop?"Droop":"Isochronous",113,76,100,()->{droop=!droop;law.setMessage(Component.literal(droop?"Droop":"Isochronous"));});law.active=edit;
        b("Apply / enable",8,191,110,()->send(true,false)).active=edit;b("Disable",122,191,78,()->send(false,false)).active=edit;b("Reset",204,191,65,()->send(false,true)).active=edit;b("Close",273,215,63,()->onClose());
    }
    private void send(boolean enabled,boolean reset){try{var t=new CompoundTag();t.putUUID("govToken",data.getUUID("govToken"));t.putBoolean("reset",reset);if(!reset){for(int j=0;j<fields.length;j++){if(j==2)t.putInt(KEYS[j],Integer.parseInt(fields[j].getValue()));else t.putDouble(KEYS[j],Double.parseDouble(fields[j].getValue()));}t.putBoolean("frequencyMode",frequency);t.putBoolean("droop",droop);t.putBoolean("enabled",enabled);}LabNetwork.request(pos,true,t);error="";}catch(IllegalArgumentException ex){error="Invalid settings";}}
    private String n(String key){return data.contains(key,99)?String.format(Locale.ROOT,"%.2f",data.getDouble(key)):"--";}
    private void line(GuiGraphics g,String s,int dx,int dy,int color){g.drawString(font,font.plainSubstrByWidth(s,336-dx),x+dx,y+dy,color,false);}
    @Override public boolean isPauseScreen(){return false;}@Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){renderBackground(g);g.fill(x,y,x+344,y+240,0xff26333c);g.fill(x,y,x+344,y+22,0xff46545c);line(g,title.getString(),8,7,0xffdce8ed);
        line(g,data.getBoolean("tripped")?"OVERSPEED TRIP":data.getBoolean("limited")?"PRIME MOVER LIMITED":data.getBoolean("enabled")?"ENABLED":"DISABLED",8,28,0xffe9c575);
        line(g,"Rotor "+n("actual")+" RPM / "+n("actualHz")+" Hz | drive "+n("source"),8,42,0xffdce8ed);line(g,"Throttle "+n("opening")+" / torque limit "+n("torque")+" N m",8,56,0xff8edab1);
        for(int j=0;j<LABELS.length;j++)line(g,LABELS[j],8+j%4*83,111+j/4*34,0xffa0b7c0);
        line(g,"Slip energy "+n("slipJ")+" J; no speed boost",8,219,0xffa0b7c0);if(!error.isEmpty())line(g,error,8,211,0xffff9985);super.render(g,mx,my,pt);}
}
