package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;import net.minecraft.client.gui.GuiGraphics;import net.minecraft.client.gui.components.*;import net.minecraft.client.gui.screens.Screen;import net.minecraft.core.BlockPos;import net.minecraft.nbt.CompoundTag;import net.minecraft.network.chat.Component;import java.util.Locale;
final class GovernorScreen extends Screen{
    private final BlockPos pos;private CompoundTag data;private int x,y,ticks,sinceReply;private EditBox[] fields;private boolean frequency,droop;private Button mode,law,apply,disable,reset;private String error="";
    GovernorScreen(BlockPos p,CompoundTag d){super(Component.literal(t("title")));pos=p;data=d;frequency=d.getBoolean("frequencyMode");droop=d.getBoolean("droop");}
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new GovernorScreen(m.pos(),m.data()));else if(mc.screen instanceof GovernorScreen s&&s.pos.equals(m.pos())&&s.data.getUUID("govToken").equals(m.data().getUUID("govToken"))){s.data=m.data();s.sinceReply=0;s.refresh();}}
    private static String t(String key,Object... args){return Component.translatable("ied.governor.ui."+key,args).getString();}
    private boolean fresh(){return sinceReply<=100;}
    private void refresh(){
        if(fields==null)return;
        boolean editable=fresh()&&data.getBoolean("editable"),safe=editable&&!data.getBoolean("numericalSuspended");
        for(var field:fields)field.setEditable(safe);
        mode.active=law.active=apply.active=reset.active=safe;disable.active=editable;
    }
    private static final String[] KEYS={"rpm","hz","poles","droopFraction","kp","ki","ramp"},LABELS={"rpm","target_hz","poles","droop_frac","kp","ki","ramp"};
    private Button b(String s,int dx,int dy,int w,Runnable r){return addRenderableWidget(Button.builder(Component.literal(s),q->r.run()).bounds(x+dx,y+dy,w,18).build());}
    @Override protected void init(){x=(width-344)/2;y=(height-240)/2;boolean edit=fresh()&&data.getBoolean("editable");fields=new EditBox[KEYS.length];
        for(int j=0;j<fields.length;j++){var f=new EditBox(font,x+8+j%4*83,y+123+j/4*34,78,17,Component.literal(t(LABELS[j])));f.setValue(j==2?Integer.toString(data.getInt(KEYS[j])):Double.toString(data.getDouble(KEYS[j])));f.setMaxLength(10);f.setEditable(edit);fields[j]=addRenderableWidget(f);}
        mode=b(frequency?t("hz_mode"):t("rpm_mode"),8,76,100,()->{frequency=!frequency;mode.setMessage(Component.literal(frequency?t("hz_mode"):t("rpm_mode")));});mode.active=edit;
        law=b(droop?t("droop"):t("iso"),113,76,100,()->{droop=!droop;law.setMessage(Component.literal(droop?t("droop"):t("iso")));});law.active=edit;
        apply=b(t("apply"),8,191,110,()->send(true,false));disable=b(t("disable"),122,191,78,()->send(false,false));reset=b(t("reset"),204,191,65,()->send(false,true));b(t("close"),273,215,63,()->onClose());refresh();
    }
    private void send(boolean enabled,boolean reset){if(!fresh()||!data.getBoolean("editable")||(enabled||reset)&&data.getBoolean("numericalSuspended"))return;try{var t=new CompoundTag();t.putUUID("govToken",data.getUUID("govToken"));t.putBoolean("reset",reset);if(!reset){for(int j=0;j<fields.length;j++){if(j==2)t.putInt(KEYS[j],enabled?Integer.parseInt(fields[j].getValue()):data.getInt(KEYS[j]));else t.putDouble(KEYS[j],enabled?Double.parseDouble(fields[j].getValue().replace(',','.')):data.getDouble(KEYS[j]));}t.putBoolean("frequencyMode",enabled?frequency:data.getBoolean("frequencyMode"));t.putBoolean("droop",enabled?droop:data.getBoolean("droop"));t.putBoolean("enabled",enabled);}LabNetwork.request(pos,true,t);error="";}catch(IllegalArgumentException ex){error=t("invalid");}}
    private String n(String key){return fresh()&&data.contains(key,99)?String.format(Locale.ROOT,"%.2f",data.getDouble(key)):"--";}
    private void line(GuiGraphics g,String s,int dx,int dy,int color){g.drawString(font,font.plainSubstrByWidth(s,336-dx),x+dx,y+dy,color,false);}
    @Override public boolean isPauseScreen(){return false;}@Override public void tick(){super.tick();if(++sinceReply==101)refresh();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){renderBackground(g);g.fill(x,y,x+344,y+240,0xff26333c);g.fill(x,y,x+344,y+22,0xff46545c);line(g,title.getString(),8,7,0xffdce8ed);
        line(g,!fresh()?t("stale"):data.getBoolean("tripped")?t("trip"):data.getBoolean("limited")?t("limited"):data.getBoolean("enabled")?t("enabled"):t("disabled"),8,28,0xffe9c575);
        line(g,t("rotor")+n("actual")+" RPM / "+n("actualHz")+t("drive")+n("source"),8,42,0xffdce8ed);line(g,t("throttle")+n("opening")+t("torque")+n("torque")+" N m",8,56,0xff8edab1);
        for(int j=0;j<LABELS.length;j++)line(g,t(LABELS[j]),8+j%4*83,111+j/4*34,0xffa0b7c0);
        line(g,t("slip")+n("slipJ")+t("slip_note"),8,213,0xffa0b7c0);if(!error.isEmpty())line(g,error,8,211,0xffff9985);super.render(g,mx,my,pt);}
}
