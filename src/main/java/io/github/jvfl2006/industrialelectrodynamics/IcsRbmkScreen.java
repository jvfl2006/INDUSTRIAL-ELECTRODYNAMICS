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

/**
 * Live 15x15 HBM reactor overview in the IED control room. All 225 cells and
 * six process screens are read from the original HBM console's snapshot.
 * No client writes to HBM. Console operations go through IED's server checks,
 * with the HBM original 20-block proximity limit and an additional OP2 gate.
 */
final class IcsRbmkScreen extends Screen {
    private final BlockPos panelPos;
    private CompoundTag data;
    private int x,y,w,h,cell,gridX,gridY,age,ticks;
    private int selected=-1;
    private String pending="";
    private Button scram,setRod,back;
    private final Button[] views=new Button[6];
    private EditBox rodPercent;

    IcsRbmkScreen(BlockPos pos,CompoundTag initial){
        super(Component.translatable("ied.ics.rbmk_title"));
        this.panelPos=pos;data=initial;
    }
    static void receive(LabNetwork.Panel packet){
        var mc=Minecraft.getInstance();
        if(!(mc.screen instanceof IcsRbmkScreen screen)
                ||!screen.panelPos.equals(packet.pos())||packet.data()==null
                ||!packet.data().hasUUID("token")||!screen.data.hasUUID("token")
                ||!screen.data.getUUID("token").equals(packet.data().getUUID("token")))return;
        screen.data=packet.data();screen.age=0;screen.refresh();
    }
    private static Component tr(String suffix){return Component.translatable("ied.ics."+suffix);}
    private CompoundTag snapshot(){return data.getCompound("rbmk");}
    private boolean ready(){return age<=100&&snapshot().getBoolean("available");}
    private boolean authorized(){return ready()&&data.getBoolean("icsCommandAuthorized")
            &&data.getBoolean("editable")&&data.getBoolean("linked")
            &&(!data.getBoolean("wiredMode")||"CONNECTED".equals(data.getString("routeStatus")));}
    @Override protected void init(){
        w=Math.min(555,width-8);h=Math.min(335,height-8);
        x=(width-w)/2;y=(height-h)/2;
        cell=Math.max(5,Math.min(13,Math.min((w-225)/15,(h-103)/15)));
        gridX=x+12;gridY=y+49;
        clearWidgets();
        int right=gridX+cell*15+13;
        int wide=Math.max(75,x+w-right-12);
        int yy=y+50;
        for(int i=0;i<6;i++){
            final int idx=i;
            views[i]=addRenderableWidget(Button.builder(Component.literal("..."),
                    b->command("rbmkScreen",idx,Double.NaN,false))
                    .bounds(right,yy+i*20,wide,18).build());
        }
        rodPercent=new EditBox(font,right,yy+130,Math.max(65,wide-74),18,tr("rbmk_rod"));
        rodPercent.setMaxLength(10);
        rodPercent.setValue("0");
        addRenderableWidget(rodPercent);
        setRod=addRenderableWidget(Button.builder(tr("rbmk_set_rod"),b->setRod())
                .bounds(right+Math.max(65,wide-74)+3,yy+130,Math.max(60,wide-Math.max(65,wide-74)-3),18).build());
        scram=addRenderableWidget(Button.builder(tr("rbmk_az5"),b->command("rbmkAz5",-1,Double.NaN,true))
                .bounds(right,yy+154,wide,21).build());
        back=addRenderableWidget(Button.builder(tr("overview_tab"),b->Minecraft.getInstance()
                .setScreen(new IcsPanelScreen(panelPos,data)))
                .bounds(right,yy+181,wide,18).build());
        refresh();
        requestGrid();
    }
    private void requestGrid(){
        var request=new CompoundTag();
        request.putBoolean("rbmkView",true);
        LabNetwork.request(panelPos,false,request);
    }
    private void refresh(){
        var pages=snapshot().getList("screens",10);
        for(int i=0;i<6;i++)if(views[i]!=null){
            String title=i<pages.size()?pages.getCompound(i).getString("type"):"NONE";
            views[i].setMessage(Component.literal((i+1)+": "+title));
            views[i].active=authorized();
        }
        if(setRod!=null)setRod.active=authorized()&&selected>=0;
        if(scram!=null)scram.active=authorized();
        if(rodPercent!=null)rodPercent.setEditable(authorized());
    }
    private void clearPending(){
        pending="";
        if(scram!=null)scram.setMessage(tr("rbmk_az5"));
        if(setRod!=null)setRod.setMessage(tr("rbmk_set_rod"));
    }
    private void setRod(){
        if(!authorized()||selected<0)return;
        try{
            double percent=Double.parseDouble(rodPercent.getValue().replace(',','.'));
            if(!Double.isFinite(percent)||percent<0||percent>100){clearPending();return;}
            command("rbmkRod",selected,percent/100.0,true);
        }catch(NumberFormatException ex){clearPending();}
    }
    private void command(String action,int index,double target,boolean twoClicks){
        if(!authorized())return;
        String operation=action+":"+index+":"+Double.toString(target);
        if(twoClicks&&!pending.equals(operation)){
            clearPending();pending=operation;
            if("rbmkAz5".equals(action))scram.setMessage(tr("rbmk_confirm"));
            else setRod.setMessage(tr("rbmk_confirm"));
            return;
        }
        clearPending();
        var req=new CompoundTag();
        req.putUUID("token",data.getUUID("token"));
        req.putString("action",action);
        req.putBoolean("confirmed",true);
        req.putLong("expectedTarget",new BlockPos(data.getInt("x"),data.getInt("y"),data.getInt("z")).asLong());
        req.putInt("index",index);
        if("rbmkRod".equals(action))req.putDouble("target",target);
        LabNetwork.request(panelPos,true,req);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0&&ready()&&mx>=gridX&&my>=gridY
                &&mx<gridX+15*cell&&my<gridY+15*cell){
            int column=(int)(mx-gridX)/cell;
            int row=(int)(my-gridY)/cell;
            selected=row*15+column;
            clearPending();refresh();
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public void tick(){
        super.tick();age++;
        if(++ticks%10==0)requestGrid();
        if(age==101)refresh();
    }
    @Override public boolean isPauseScreen(){return false;}
    private void draw(GuiGraphics g,String msg,int dx,int dy,int max,int color){
        g.drawString(font,font.plainSubstrByWidth(msg,max),x+dx,y+dy,color,false);
    }
    private static int tint(CompoundTag cell){
        if(!cell.contains("type",8))return 0xff31404a;
        String type=cell.getString("type");
        if(cell.contains("heat",99)&&cell.getDouble("maxHeat")>0){
            double ratio=cell.getDouble("heat")/cell.getDouble("maxHeat");
            if(ratio>=0.9)return 0xffdc5d5b;
            if(ratio>=0.65)return 0xffcaaa58;
        }
        if(type.contains("CONTROL"))return 0xff7aa4e6;
        if(type.contains("FUEL"))return 0xffbba476;
        return 0xff709a94;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partialTick){
        renderBackground(g);
        g.fill(x-2,y-2,x+w+2,y+h+2,0xff687f8c);
        g.fill(x,y,x+w,y+h,0xff1e303a);
        g.fill(x,y+30,x+w,y+32,0xff91b4be);
        draw(g,title.getString(),12,11,w-24,0xffe9f4f8);
        draw(g,tr("rbmk_core").getString()+" | 15 x 15",12,36,225,0xffd0e6ea);
        var snap=snapshot();var cells=snap.getList("cells",10);
        if(ready()&&cells.size()==225){
            for(int row=0;row<15;row++)for(int column=0;column<15;column++){
                int index=row*15+column;
                int ax=gridX+column*cell,ay=gridY+row*cell;
                int color=tint(cells.getCompound(index));
                g.fill(ax,ay,ax+cell-1,ay+cell-1,color);
                if(index==selected){
                    g.fill(ax,ay,ax+cell,ay+1,0xffffffff);
                    g.fill(ax,ay+cell-1,ax+cell,ay+cell,0xffffffff);
                }
            }
        }else draw(g,tr("rbmk_unavailable").getString(),12,55,210,0xffe0a9a2);
        int below=gridY+cell*15+4-y;
        if(selected>=0&&selected<cells.size()){
            var c=cells.getCompound(selected);
            String v="["+selected%15+","+selected/15+"] "+c.getString("type");
            if(c.contains("heat",99))v+=String.format(Locale.ROOT," | %.1f",c.getDouble("heat"));
            draw(g,v,12,Math.min(h-15,below),Math.min(w-20,cell*15+30),0xffe3ece9);
        }
        int right=gridX+cell*15+13-x;
        draw(g,tr("rbmk_screens").getString(),right,34,w-right-10,0xffbcdce3);
        if(ready()&&selected>=0&&selected<cells.size()){
            var c=cells.getCompound(selected);
            String meta=c.contains("level",99)?String.format(Locale.ROOT,"Rod: %.1f%%",
                    c.getDouble("level")*100.0):tr("rbmk_select_rod").getString();
            draw(g,meta,right,173,w-right-8,0xffd4c89b);
        }
        if(!authorized())draw(g,tr("rbmk_read_only").getString(),right,251,w-right-5,0xfff1bbaa);
        super.render(g,mx,my,partialTick);
    }
}
