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
final class DcDcScreen extends Screen {
    private final BlockPos pos;
    private final boolean industrial;
    private CompoundTag data;
    private int x,y,w,h,ticks,age;
    private EditBox voltage,current,power;
    private Button apply,stop;
    private String error="";
    private DcDcScreen(BlockPos p,CompoundTag d){
        super(Component.literal("IED | DC-DC "+d.getString("rating")));
        pos=p;data=d;industrial="INDUSTRIAL".equals(d.getString("rating"));
    }
    static void receive(LabNetwork.Panel m){
        var mc=Minecraft.getInstance();
        if(m.open())mc.setScreen(new DcDcScreen(m.pos(),m.data()));
        else if(mc.screen instanceof DcDcScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.age=0;s.refresh();}
    }
    private boolean editable(){return age<=100&&data.getBoolean("editable");}
    private void refresh(){if(apply==null)return;apply.active=stop.active=editable();voltage.setEditable(editable());current.setEditable(editable());power.setEditable(editable());}
    private EditBox field(String key,int dx,int dy){
        var f=new EditBox(font,x+dx,y+dy,94,18,Component.literal(key));
        f.setMaxLength(18);f.setValue(Double.toString(data.getDouble(key)));return addRenderableWidget(f);
    }
    private Button button(String label,int dx,int dy,int width,Runnable action){return addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x+dx,y+dy,width,20).build());}
    @Override protected void init(){
        w=industrial?340:320;h=industrial?230:200;x=(width-w)/2;y=(height-h)/2;
        int dy=h-66;
        voltage=field("target",8,dy);current=field("amps",113,dy);power=field("watts",218,dy);
        apply=button("Apply / Enable",8,h-39,120,()->send(true));stop=button("Disable",134,h-39,80,()->send(false));button("Close",220,h-39,84,this::onClose);refresh();
    }
    private double parse(EditBox f){double v=Double.parseDouble(f.getValue().replace(',','.'));if(!Double.isFinite(v))throw new IllegalArgumentException();return v;}
    private void send(boolean enable){
        if(!editable())return;
        try{var t=new CompoundTag();t.putDouble("target",enable?parse(voltage):data.getDouble("target"));t.putDouble("amps",enable?parse(current):data.getDouble("amps"));t.putDouble("watts",enable?parse(power):data.getDouble("watts"));if(t.getDouble("target")<1||t.getDouble("amps")<0||t.getDouble("watts")<0)throw new IllegalArgumentException();t.putBoolean("enabled",enable);LabNetwork.request(pos,true,t);error="";}catch(IllegalArgumentException e){error="Invalid settings";}
    }
    private String n(String k){return age<=100&&(!java.util.Set.of("inputV","outputV","inputW","outputW","efficiency").contains(k)||data.getBoolean("measured"))&&data.contains(k,99)&&Double.isFinite(data.getDouble(k))?String.format(Locale.ROOT,"%.2f",data.getDouble(k)):"--";}
    private String amps(String v,String p){double a=data.getDouble(v),b=data.getDouble(p);return age<=100&&data.getBoolean("measured")&&Math.abs(a)>1e-6&&Double.isFinite(b/a)?String.format(Locale.ROOT,"%.2f",Math.abs(b/a)):"--";}
    private void line(GuiGraphics g,String s,int dx,int dy,int color){g.drawString(font,font.plainSubstrByWidth(s,w-dx-8),x+dx,y+dy,color,false);}
    @Override public void tick(){super.tick();if(++age==101)refresh();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);int accent=industrial?0xffe8c18b:0xff8ee5d5,fg=0xffdce8ed;
        g.fill(x,y,x+w,y+h,industrial?0xff24292d:0xff172329);g.fill(x,y,x+w,y+24,0xff34434a);
        line(g,title.getString(),8,8,accent);line(g,age>100?"STALE":data.getBoolean("enabled")?"ENABLED":"DISABLED",w-86,8,fg);
        int right=w/2+4;g.fill(x+8,y+30,x+w/2-4,y+78,0xff10171b);g.fill(x+right,y+30,x+w-8,y+78,0xff10171b);
        line(g,"DC INPUT",13,34,fg);line(g,n("inputV")+" V / "+amps("inputV","inputW")+" A",13,48,accent);line(g,n("inputW")+" W",13,63,fg);
        line(g,"DC OUTPUT",right+5,34,fg);line(g,n("outputV")+" V / "+amps("outputV","outputW")+" A",right+5,48,accent);line(g,n("outputW")+" W",right+5,63,fg);
        line(g,"Temperature: "+n("temperature")+" C",8,85,accent);line(g,"Buffer: "+n("stored")+" J",right,85,fg);
        line(g,"Total loss: "+n("lossJ")+" J",8,99,fg);
        line(g,"Mode: "+(age<=100?data.getString("mode"):"--"),right,99,accent);
        line(g,"Efficiency: "+n("efficiency")+"% / nominal "+n("nominalEfficiency")+"%",8,112,fg);
        if(industrial){line(g,"Unresolved energy: "+n("unresolvedJ")+" J",8,128,fg);}
        int dy=h-77;line(g,"Target V",8,dy,fg);line(g,"Limit A",113,dy,fg);line(g,"Limit W",218,dy,fg);
        if(!error.isEmpty())line(g,error,8,h-13,0xffff9985);super.render(g,mx,my,partial);
    }
}
