package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.*;

final class ProtectionScreen extends Screen{
    private static final int W=332,H=252, GREEN=0xffa1dfb3,GRAY=0xffb3c0ba,RED=0xffee846e;
    private final BlockPos pos;private CompoundTag data;private int x,y,ticks;
    private final Map<String,EditBox> fields=new LinkedHashMap<>();
    private Button close,open,reset,sequence,test;private boolean reverse;
    ProtectionScreen(BlockPos p,CompoundTag n){super(Component.translatable("block.industrialelectrodynamics."+n.getString("device")));pos=p;data=n;reverse=n.getBoolean("reverse");}
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new ProtectionScreen(m.pos(),m.data()));else if(mc.screen instanceof ProtectionScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.refresh();}}
    private String mode(){return data.getString("mode");}
    private boolean surge(){return mode().equals("SURGE");}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;clearWidgets();fields.clear();close=open=reset=sequence=test=null;
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+245,y+222,75,20).build());
        if(surge())return;
        String[] keys=switch(mode()){case "DIFFERENTIAL"->new String[]{"leakage","delay"};case "VOLTAGE"->new String[]{"nominal","delay"};case "PHASE"->new String[]{"nominal","delay","imbalance"};default->new String[]{"amps"};};
        for(int j=0;j<keys.length;j++){String k=keys[j];var e=new EditBox(font,x+12+103*j,y+187,96,18,Component.literal(k));e.setValue(Double.toString(data.getDouble(k)));e.setMaxLength(16);fields.put(k,e);addRenderableWidget(e);}
        if(mode().equals("DIFFERENTIAL"))test=addRenderableWidget(Button.builder(Component.literal("Test DR"),b->{var n=new CompoundTag();n.putBoolean("test",true);LabNetwork.request(pos,true,n);}).bounds(x+245,y+145,75,18).build());
        if(mode().equals("PHASE"))sequence=addRenderableWidget(Button.builder(Component.literal(reverse?"ACB":"ABC"),b->{reverse=!reverse;b.setMessage(Component.literal(reverse?"ACB":"ABC"));}).bounds(x+245,y+145,75,18).build());
        open=addRenderableWidget(Button.builder(Component.literal("Open"),b->send(false,false)).bounds(x+12,y+222,70,20).build());
        close=addRenderableWidget(Button.builder(Component.literal("Close / apply"),b->send(true,false)).bounds(x+87,y+222,88,20).build());
        reset=addRenderableWidget(Button.builder(Component.literal("Reset"),b->send(false,true)).bounds(x+180,y+222,60,20).build());refresh();
    }
    private void refresh(){
        boolean edit=data.getBoolean("editable");fields.values().forEach(e->e.setEditable(edit));
        if(close!=null){close.active=edit&&!data.getBoolean("tripped");open.active=edit;reset.active=edit&&data.getBoolean("tripped")&&data.getDouble("heat")<=.85;if(sequence!=null)sequence.active=edit;if(test!=null)test.active=edit&&data.getBoolean("closed")&&!data.getBoolean("testing");}
    }
    private void send(boolean closed,boolean reset){
        try{var n=new CompoundTag();for(String k:new String[]{"amps","leakage","nominal","delay","imbalance"})n.putDouble(k,data.getDouble(k));
            for(var e:fields.entrySet())n.putDouble(e.getKey(),Double.parseDouble(e.getValue().getValue().replace(',','.')));
            n.putBoolean("reverse",reverse);n.putBoolean("closed",closed);n.putBoolean("reset",reset);LabNetwork.request(pos,true,n);
        }catch(NumberFormatException ignored){}
    }
    private void text(GuiGraphics g,String s,int a,int b,int col){g.drawString(font,s,x+a,y+b,col,false);}
    private String num(String k){return String.format(Locale.ROOT,"%.2f",data.getDouble(k));}
    private void bar(GuiGraphics g,int yy,double f,int col){g.fill(x+12,y+yy,x+320,y+yy+7,0xff101e23);g.fill(x+12,y+yy,x+12+(int)(308*Math.max(0,Math.min(1,f))),y+yy+7,col);}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff819092);g.fill(x,y,x+W,y+H,0xff293438);g.fill(x+2,y+2,x+W-2,y+24,0xff465459);
        text(g,title.getString(),10,8,0xffeee9d8);
        boolean trip=data.getBoolean("tripped"),on=data.getBoolean("closed");
        text(g,trip?"TRIPPED / "+data.getString("cause"):surge()?"SHUNT / READY":data.getBoolean("testing")?"RESIDUAL TEST ACTIVE":on?"CONTACTS CLOSED":"CONTACTS OPEN",12,34,trip?RED:GREEN);
        g.fill(x+12,y+49,x+320,y+130,0xff101e23);
        if(surge()){
            text(g,"Parallel surge clamp | bidirectional",20,57,GRAY);text(g,"Knee (instantaneous): "+num("knee")+" V",20,73,GREEN);
            text(g,"Voltage "+num("surgeV")+" V | Current "+num("surgeI")+" A",20,89,GREEN);
            text(g,"Dissipation "+num("surgeW")+" W",20,105,GRAY);
            text(g,"Absorbed "+num("surgeEnergy")+" / "+num("energyLimit")+" J",12,141,GRAY);
            bar(g,156,data.getDouble("surgeEnergy")/Math.max(1,data.getDouble("energyLimit")),trip?RED:GREEN);
            text(g,trip?"Replace worn surge device":"Connect across the protected conductors",12,177,GRAY);
        }else{
            int poles=data.getInt("poles");
            for(int j=0;j<poles;j++){
                int xx=31+j*24;g.fill(x+xx,y+63,x+xx+2,y+81,GRAY);g.fill(x+xx,y+100,x+xx+2,y+118,GRAY);
                if(on)g.fill(x+xx,y+81,x+xx+2,y+100,GREEN);
                else for(int a=0;a<19;a++)g.fill(x+xx+a/2,y+81+a,x+xx+a/2+2,y+82+a,trip?RED:GRAY);
            }
            text(g,"I max "+num("current")+" A",153,58,GREEN);
            text(g,String.format(Locale.ROOT,"Residual %.2f mA",1000*data.getDouble("residual")),153,74,GREEN);
            text(g,"U "+num("minV")+" - "+num("maxV")+" V",153,90,GRAY);
            text(g,"Heat "+num("heat")+" | "+data.getString("sequence"),153,106,GRAY);
            text(g,mode().equals("PHASE")?"Unbalance "+num("unbalance")+" %":"Nominal "+num("rating")+" A | loss "+num("lossJ")+" J",12,139,GRAY);
            bar(g,157,data.getDouble("heat")/1.44,trip?RED:GREEN);
            int j=0;for(String k:fields.keySet()){String label=switch(k){case "amps"->"Trip RMS A";case "leakage"->"Residual A";case "nominal"->"Nominal V RMS";case "delay"->"Delay s";case "imbalance"->"Unbalance %";default->k;};text(g,label,12+103*j++,175,GRAY);}
        }
        super.render(g,mx,my,pt);
    }
}
