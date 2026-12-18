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

final class DcDcPanel extends Screen{
    private final BlockPos pos;
    private CompoundTag data;
    private EditBox volts,amps,watts;
    private Button apply,disable;
    private int age,x,y,tick;
    private String error="";
    private DcDcPanel(BlockPos pos,CompoundTag d){super(Component.literal("DC-DC | "+d.getString("rating")));this.pos=pos;data=d;}
    static void receive(LabNetwork.Panel packet){
        var mc=Minecraft.getInstance();
        if(packet.open())mc.setScreen(new DcDcPanel(packet.pos(),packet.data()));
        else if(mc.screen instanceof DcDcPanel panel&&panel.pos.equals(packet.pos())){panel.data=packet.data();panel.age=0;panel.refresh();}
    }
    private EditBox edit(String key,int dx){
        var f=new EditBox(font,x+dx,y+130,94,19,Component.literal(key));
        f.setMaxLength(16);f.setValue(Double.toString(data.getDouble(key)));return addRenderableWidget(f);
    }
    @Override protected void init(){
        x=(width-320)/2;y=(height-202)/2;
        volts=edit("target",9);amps=edit("amps",113);watts=edit("watts",217);
        apply=addRenderableWidget(Button.builder(Component.literal("Apply / Enable"),b->send(true)).bounds(x+9,y+160,125,20).build());
        disable=addRenderableWidget(Button.builder(Component.literal("Disable"),b->send(false)).bounds(x+140,y+160,79,20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(x+226,y+160,85,20).build());
        refresh();
    }
    private boolean editable(){return age<=100&&data.getBoolean("editable")&&!data.getBoolean("numericalSuspended");}
    private void refresh(){if(apply==null)return;apply.active=disable.active=editable();volts.setEditable(editable());amps.setEditable(editable());watts.setEditable(editable());}
    private double numeric(EditBox f,String key,double min){
        double v=Double.parseDouble(f.getValue().replace(',','.'));
        if(!Double.isFinite(v)||v<min||v>data.getDouble(key))throw new IllegalArgumentException();
        return v;
    }
    private void send(boolean enabled){
        if(!editable())return;
        try{
            var n=new CompoundTag();n.putBoolean("enabled",enabled);
            n.putDouble("target",enabled?numeric(volts,"maxVolts",.1):data.getDouble("target"));
            n.putDouble("amps",enabled?numeric(amps,"maxAmps",.01):data.getDouble("amps"));
            n.putDouble("watts",enabled?numeric(watts,"maxWatts",1):data.getDouble("watts"));
            LabNetwork.request(pos,true,n);error="";
        }catch(IllegalArgumentException ex){error="Invalid setting or limit exceeded";}
    }
    private String n(String key){return age<=100&&data.contains(key,99)?String.format(Locale.ROOT,"%.2f",data.getDouble(key)):"--";}
    @Override public void tick(){super.tick();if(++age==101)refresh();if(++tick%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta){
        renderBackground(g);g.fill(x,y,x+320,y+202,0xff19252b);g.fill(x,y,x+320,y+24,0xff35454f);
        g.drawString(font,title,x+9,y+8,0xffbceadd,false);
        g.drawString(font,age>100?"OFFLINE":data.getString("mode"),x+220,y+8,0xffa7e5d3,false);
        g.fill(x+9,y+31,x+155,y+77,0xff0b181a);g.fill(x+165,y+31,x+311,y+77,0xff0b181a);
        g.drawString(font,"INPUT",x+15,y+37,0xffd4e2e7,false);g.drawString(font,"OUTPUT",x+171,y+37,0xffd4e2e7,false);
        g.drawString(font,n("vin")+" V",x+15,y+51,0xff8ee5d5,false);g.drawString(font,n("vout")+" V",x+171,y+51,0xff8ee5d5,false);
        g.drawString(font,n("iin")+" A",x+15,y+64,0xffd4e2e7,false);g.drawString(font,n("iout")+" A",x+171,y+64,0xffd4e2e7,false);
        g.drawString(font,"Buffer: "+n("buffer")+" J",x+9,y+85,0xffd4e2e7,false);
        g.drawString(font,"Losses: "+n("lossJ")+" J",x+9,y+99,0xffd4e2e7,false);
        g.drawString(font,"Voltage (V)",x+9,y+118,0xffd4e2e7,false);g.drawString(font,"Current (A)",x+113,y+118,0xffd4e2e7,false);g.drawString(font,"Power (W)",x+217,y+118,0xffd4e2e7,false);
        if(!error.isEmpty())g.drawString(font,error,x+9,y+185,0xffff997d,false);
        super.render(g,mouseX,mouseY,delta);
    }
}
