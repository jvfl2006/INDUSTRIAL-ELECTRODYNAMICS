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

/** Existing IED panel UI style with independent slot selection and range configuration. */
final class RorMultiPanelScreen extends Screen {
    private final BlockPos pos;private CompoundTag data;
    private int slot,ticks,age;
    private EditBox channel,min,max;
    private Button range,apply,clear,save;
    private boolean enabled;
    RorMultiPanelScreen(BlockPos pos,CompoundTag data){super(Component.translatable("ied.rormulti.title"));this.pos=pos;this.data=data;}
    static void receive(LabNetwork.Panel packet){
        var mc=Minecraft.getInstance();
        if(!(mc.screen instanceof RorMultiPanelScreen s)||!s.pos.equals(packet.pos())||!packet.data().hasUUID("token")||!s.data.hasUUID("token")||!s.data.getUUID("token").equals(packet.data().getUUID("token")))return;
        if(!"ror_multi".equals(packet.data().getString("device"))){mc.setScreen("matrix".equals(packet.data().getString("device"))?new IcsMatrixScreen(packet.pos(),packet.data()):new IcsPanelScreen(packet.pos(),packet.data()));return;}
        s.data=packet.data();s.age=0;s.buttons();
    }
    private static Component tr(String key){return Component.translatable("ied.rormulti."+key);}
    private int cap(){return Math.max(1,Math.min(6,data.getInt("capacity")));}
    private CompoundTag row(int index){return data.getList("rorRows",10).getCompound(index);}
    private int w(){return Math.min(360,width-12);}
    private int h(){return 112+cap()*20;}
    private int x(){return (width-w())/2;}private int y(){return (height-h())/2;}
    private boolean editable(){return age<=100&&data.getBoolean("editable");}
    private EditBox edit(int px,int py,int width,String value,int maxLength){
        var box=new EditBox(font,px,py,width,18,Component.empty());box.setMaxLength(maxLength);box.setValue(value);return addRenderableWidget(box);
    }
    @Override protected void init(){
        clearWidgets();slot=Math.min(slot,cap()-1);int left=x()+10,top=y(),ww=w()-20;
        for(int i=0;i<cap();i++){final int n=i;
            addRenderableWidget(Button.builder(Component.literal(Integer.toString(i+1)),b->{slot=n;init();}).bounds(left,top+24+i*20,26,18).build());
        }
        int yy=top+24+cap()*20;var r=row(slot);enabled=r.getBoolean("rangeEnabled");
        channel=edit(left,yy,ww-110,r.getString("channel"),32);
        apply=addRenderableWidget(Button.builder(tr("bind"),b->bind(channel.getValue().trim())).bounds(left+ww-106,yy,58,18).build());
        clear=addRenderableWidget(Button.builder(tr("clear"),b->bind("")).bounds(left+ww-45,yy,45,18).build());
        int each=(ww-100)/2;min=edit(left,yy+25,each,Double.toString(r.getDouble("min")),20);max=edit(left+each+2,yy+25,each,Double.toString(r.getDouble("max")),20);
        range=addRenderableWidget(Button.builder(tr(enabled?"range_on":"range_off"),b->{enabled=!enabled;b.setMessage(tr(enabled?"range_on":"range_off"));}).bounds(left+2*each+4,yy+25,46,18).build());
        save=addRenderableWidget(Button.builder(tr("save"),b->applyRange()).bounds(left+ww-45,yy+25,45,18).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(left,yy+50,ww,18).build());buttons();
    }
    private void buttons(){if(apply==null)return;boolean e=editable();apply.active=e;clear.active=e&&row(slot).getBoolean("linked");range.active=save.active=e&&row(slot).getBoolean("linked");channel.setEditable(e);min.setEditable(e);max.setEditable(e);}
    private CompoundTag command(String action){var req=new CompoundTag();req.putUUID("token",data.getUUID("token"));req.putString("action",action);req.putInt("slot",slot);return req;}
    private void bind(String value){if(!editable()||!value.isEmpty()&&!value.matches("[A-Za-z0-9_.-]{1,32}"))return;var req=command("rorSlot");req.putString("channel",value);LabNetwork.request(pos,true,req);}
    private void applyRange(){if(!editable())return;try{double lo=Double.parseDouble(min.getValue()),hi=Double.parseDouble(max.getValue());if(!Double.isFinite(lo)||!Double.isFinite(hi)||lo>hi)return;var req=command("rorRange");req.putBoolean("enabled",enabled);req.putDouble("min",lo);req.putDouble("max",hi);LabNetwork.request(pos,true,req);}catch(NumberFormatException ignored){}}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();age++;if(++ticks%20==0)LabNetwork.request(pos,false,new CompoundTag());if(age==101)buttons();}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g);int left=x()+10,top=y(),ww=w()-20;g.fill(x(),top,x()+w(),top+h(),0xff17252e);g.fill(x(),top,x()+w(),top+3,0xff39c4b2);g.drawString(font,title,left,top+8,0xffe1eff5,false);
        for(int i=0;i<cap();i++){var r=row(i);int yy=top+24+i*20;g.fill(left+29,yy,left+ww,yy+18,i==slot?0xff34515b:0xff22363f);
            String value=r.getBoolean("valid")?String.format(Locale.ROOT,"%.5g %s",r.getDouble("value"),r.getString("unit")):r.getString("quality");
            String label=r.getBoolean("linked")?r.getString("channel"):"---";g.drawString(font,font.plainSubstrByWidth(label,Math.max(20,ww-35-font.width(value)-7)),left+34,yy+5,r.getBoolean("active")?0xffffba70:0xffc6e5df,false);
            g.drawString(font,value,left+ww-font.width(value)-5,yy+5,r.getBoolean("valid")?0xff80e2ac:0xffc0c4c8,false);
        }
        super.render(g,mouseX,mouseY,partial);
    }
}
