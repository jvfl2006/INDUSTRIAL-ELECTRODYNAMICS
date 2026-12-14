package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsMatrixState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * Physical six-channel SCADA wall display. All rows are independent and use
 * actual authoritative server telemetry; invalid targets never become zero.
 * No fake simulated readouts, client-side machine writes or loaded-chunk hacks.
 */
final class IcsMatrixScreen extends Screen {
    private final BlockPos pos;
    private CompoundTag data;
    private int x,y,age,ticks;
    private final EditBox[][] fields=new EditBox[IcsMatrixState.CHANNELS][4];
    private final Button[] apply=new Button[IcsMatrixState.CHANNELS];
    private final Button[] clear=new Button[IcsMatrixState.CHANNELS];
    private Button wireToggle;
    private static final int W=538,H=300;

    IcsMatrixScreen(BlockPos position,CompoundTag data){
        super(Component.translatable("ied.ics.matrix_title"));
        this.pos=position;this.data=data;
    }

    static void receive(LabNetwork.Panel packet){
        var mc=Minecraft.getInstance();
        if(!(mc.screen instanceof IcsMatrixScreen screen)
                ||!screen.pos.equals(packet.pos())||packet.data()==null
                ||!packet.data().hasUUID("token")||!screen.data.hasUUID("token")
                ||!packet.data().getUUID("token").equals(screen.data.getUUID("token")))return;
        screen.data=packet.data();screen.age=0;screen.refreshButtons();
    }

    private static Component tr(String key){return Component.translatable("ied.ics."+key);}
    private EditBox field(int xx,int yy,int width,String value,int cap){
        var input=new EditBox(font,xx,yy,width,18,Component.empty());
        input.setMaxLength(cap);input.setValue(value);
        return addRenderableWidget(input);
    }
    private static String val(CompoundTag row,String key){
        return row.getBoolean("linked")?Integer.toString(row.getInt(key)):"";
    }
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;
        clearWidgets();
        var records=data.getList("matrix",10);
        for(int i=0;i<IcsMatrixState.CHANNELS;i++){
            var row=i<records.size()?records.getCompound(i):new CompoundTag();
            int yy=y+63+i*33;
            fields[i][0]=field(x+31,yy,52,val(row,"x"),11);
            fields[i][1]=field(x+88,yy,52,val(row,"y"),11);
            fields[i][2]=field(x+145,yy,52,val(row,"z"),11);
            fields[i][3]=field(x+201,yy,112,row.getString("metric"),48);
            int channel=i;
            apply[i]=addRenderableWidget(Button.builder(tr("apply_alarm"),button->apply(channel))
                    .bounds(x+319,yy,89,18).build());
            clear[i]=addRenderableWidget(Button.builder(tr("unlink"),button->clear(channel))
                    .bounds(x+414,yy,103,18).build());
        }
        wireToggle=addRenderableWidget(Button.builder(wireText(),button->wire())
                .bounds(x+17,y+270,332,20).build());
        addRenderableWidget(Button.builder(tr("access_open"),button->
                Minecraft.getInstance().setScreen(new IcsAccessScreen(pos,data)))
                .bounds(x+354,y+270,73,20).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),button->onClose())
                .bounds(x+431,y+270,86,20).build());
        refreshButtons();
    }
    private Component wireText(){
        return tr(data.getBoolean("wiredMode")?"wired_enabled":"wired_disabled");
    }
    private boolean allowed(){return age<=100&&data.getBoolean("editable");}
    private void refreshButtons(){
        boolean enabled=allowed();
        for(int i=0;i<IcsMatrixState.CHANNELS;i++){
            apply[i].active=enabled;
            clear[i].active=enabled&&data.getList("matrix",10).size()>i
                    &&data.getList("matrix",10).getCompound(i).getBoolean("linked");
            for(var f:fields[i])f.setEditable(enabled);
        }
        if(wireToggle!=null){wireToggle.active=enabled;wireToggle.setMessage(wireText());}
    }
    private CompoundTag base(String action,int slot){
        var request=new CompoundTag();
        request.putUUID("token",data.getUUID("token"));
        request.putString("action",action);
        request.putInt("slot",slot);
        return request;
    }
    private void apply(int slot){
        if(!allowed())return;
        try{
            var request=base("matrixSlot",slot);
            request.putInt("x",Integer.parseInt(fields[slot][0].getValue()));
            request.putInt("y",Integer.parseInt(fields[slot][1].getValue()));
            request.putInt("z",Integer.parseInt(fields[slot][2].getValue()));
            request.putString("metric",fields[slot][3].getValue().trim());
            LabNetwork.request(pos,true,request);
        }catch(NumberFormatException ignored){}
    }
    private void clear(int slot){
        if(allowed())LabNetwork.request(pos,true,base("matrixClear",slot));
    }
    private void wire(){
        if(!allowed())return;
        var request=base("networkMode",0);
        request.putBoolean("wired",!data.getBoolean("wiredMode"));
        LabNetwork.request(pos,true,request);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        super.tick();age++;
        if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());
        if(age==101)refreshButtons();
    }
    private void text(GuiGraphics g,String value,int dx,int dy,int max,int color){
        g.drawString(font,font.plainSubstrByWidth(value,max),x+dx,y+dy,color,false);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g);
        g.fill(x-2,y-2,x+W+2,y+H+2,0xff617e86);
        g.fill(x,y,x+W,y+H,0xff202e36);
        g.fill(x,y+32,x+W,y+34,0xff84bccc);
        text(g,title.getString(),14,12,W-28,0xffedf3f5);
        text(g,"#    X        Y        Z          SIGNAL",18,45,300,0xff9fbec8);
        var rows=data.getList("matrix",10);
        for(int i=0;i<IcsMatrixState.CHANNELS;i++){
            int yy=63+i*33;
            var row=i<rows.size()?rows.getCompound(i):new CompoundTag();
            g.fill(x+10,y+yy-4,x+W-10,y+yy+29,i%2==0?0xff283942:0xff25353e);
            text(g,Integer.toString(i+1),16,yy+5,15,0xffdbecf0);
            String quality=row.getString("quality");
            if(quality.isBlank())quality="OFFLINE";
            String value=row.getBoolean("hasValue")
                    ?String.format(java.util.Locale.ROOT,"%.4g %s",row.getDouble("value"),row.getString("unit"))
                    :quality;
            text(g,value,319,yy+19,186,"GOOD".equals(quality)?0xff9ed7bc:0xffedc894);
        }
        super.render(g,mouseX,mouseY,partial);
    }
}
