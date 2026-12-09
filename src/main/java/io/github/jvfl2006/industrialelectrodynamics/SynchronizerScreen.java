package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;import net.minecraft.client.gui.GuiGraphics;import net.minecraft.client.gui.components.*;import net.minecraft.client.gui.screens.Screen;import net.minecraft.core.BlockPos;import net.minecraft.nbt.CompoundTag;import net.minecraft.network.chat.Component;import java.util.Locale;
final class SynchronizerScreen extends Screen{
    private final BlockPos pos;private CompoundTag data;private int x,y,ticks,sinceReply;private EditBox[] fields;private Button close,arm,open,reset,apply;private String error="";
    private static String t(String key,Object... args){return Component.translatable("ied.sync.ui."+key,args).getString();}
    private boolean fresh(){return sinceReply<=100;}
    private static final String[] KEYS={"vLimit","hzLimit","angleLimit","stableLimit"},LABELS={"delta_v","delta_hz","angle_deg","hold"};
    SynchronizerScreen(BlockPos p,CompoundTag d){super(Component.literal(t("title")));pos=p;data=d;}
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new SynchronizerScreen(m.pos(),m.data()));else if(mc.screen instanceof SynchronizerScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.sinceReply=0;s.refresh();}}
    private Button b(String s,int dx,int dy,int w,Runnable r){return addRenderableWidget(Button.builder(Component.literal(s),q->r.run()).bounds(x+dx,y+dy,w,18).build());}
    @Override protected void init(){x=(width-344)/2;y=(height-240)/2;boolean edit=data.getBoolean("editable");fields=new EditBox[4];
        for(int j=0;j<4;j++){var f=new EditBox(font,x+8+j*83,y+159,78,17,Component.literal(t(LABELS[j])));f.setValue(Double.toString(data.getDouble(KEYS[j])));f.setEditable(edit);fields[j]=addRenderableWidget(f);}
        close=b(t("close"),8,185,75,()->cmd("close"));arm=b(t("arm"),88,185,85,()->cmd("arm"));open=b(t("open"),178,185,70,()->cmd("open"));reset=b(t("reset"),253,185,83,()->cmd("reset"));
        apply=b(t("limits"),8,213,120,()->{try{var t=new CompoundTag();for(int j=0;j<4;j++)t.putDouble(KEYS[j],Double.parseDouble(fields[j].getValue().replace(',','.')));LabNetwork.request(pos,true,t);error="";}catch(IllegalArgumentException ex){error=t("invalid");}});b(t("close_ui"),265,213,71,()->onClose());refresh();
    }
    private void cmd(String key){if(!fresh()||!data.getBoolean("editable")||data.getBoolean("numericalSuspended")&&!key.equals("open"))return;var t=new CompoundTag();t.putBoolean(key,true);LabNetwork.request(pos,true,t);}
    private void refresh(){if(close!=null){
        boolean edit=fresh()&&data.getBoolean("editable"),safe=edit&&!data.getBoolean("numericalSuspended");
        close.active=safe&&data.getBoolean("ready")&&!data.getBoolean("closed");
        arm.active=safe&&!data.getBoolean("closed")&&data.getString("fault").isEmpty();
        open.active=edit;reset.active=apply.active=safe;for(var field:fields)field.setEditable(safe);
    }}
    private String n(String key){return fresh()&&!data.getBoolean("numericalSuspended")&&data.contains(key,99)?String.format(Locale.ROOT,"%.2f",data.getDouble(key)):"--";}
    private void line(GuiGraphics g,String s,int dx,int dy,int color){g.drawString(font,font.plainSubstrByWidth(s,336-dx),x+dx,y+dy,color,false);}
    @Override public boolean isPauseScreen(){return false;}@Override public void tick(){super.tick();if(++sinceReply==101)refresh();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x,y,x+344,y+240,0xff26333c);g.fill(x,y,x+344,y+22,0xff46545c);line(g,title.getString(),8,7,0xffdce8ed);
        int cx=x+64,cy=y+84;for(int j=0;j<360;j+=6){double a=j*Math.PI/180;int px=cx+(int)(36*Math.sin(a)),py=cy-(int)(36*Math.cos(a));g.fill(px,py,px+1,py+1,0xffa0b7c0);}
        if(fresh()&&!data.getBoolean("numericalSuspended")&&data.getBoolean("measured")){double a=Math.toRadians(data.getDouble("angle"));for(int r=0;r<31;r++){int px=cx+(int)(r*Math.sin(a)),py=cy-(int)(r*Math.cos(a));g.fill(px,py,px+2,py+2,0xffe9c575);}}
        line(g,"0",61,39,0xffdce8ed);line(g,t("generator")+n("generatorV")+" V / "+n("generatorHz")+" Hz",110,38,0xffdce8ed);line(g,t("bus")+n("busV")+" V / "+n("busHz")+" Hz",110,53,0xffdce8ed);
        line(g,t("angle")+n("angle")+t("slip")+n("deltaHz")+" Hz",110,68,0xffe9c575);line(g,t("sequence")+(data.getBoolean("sequenceMatch")?t("match"):t("different")),110,83,0xffa0b7c0);
        line(g,!fresh()?t("stale"):data.getBoolean("numericalSuspended")?t("suspended"):data.getBoolean("closed")?t("closed"):data.getBoolean("ready")?t("ready"):data.getBoolean("armed")?t("armed"):t("blocked"),110,98,data.getBoolean("ready")?0xff8edab1:0xffff9985);
        line(g,data.getString("fault").isEmpty()?t("window")+n("stable")+" s":data.getString("fault"),110,113,0xffa0b7c0);
        for(int j=0;j<4;j++)line(g,t(LABELS[j]),8+j*83,147,0xffa0b7c0);if(!error.isEmpty())line(g,error,138,220,0xffff9985);super.render(g,mx,my,pt);
    }
}
