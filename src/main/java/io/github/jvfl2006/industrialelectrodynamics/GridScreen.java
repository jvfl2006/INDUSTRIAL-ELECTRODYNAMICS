package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Native panel with an animated contact diagram, live electrical measurements and protection controls. */
public final class GridScreen extends Screen {
 private static final int W=316,H=224;
 private static final int TEXT=0xffe1e4dc,GRAY=0xffa4b5b5,AMBER=0xffe6b56c,GREEN=0xff98d5a5,RED=0xffef7159;
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks;private EditBox setting;private Button open,close,reset;private boolean info;
 private GridScreen(BlockPos p,CompoundTag d){super(Component.translatable("block.industrialelectrodynamics."+d.getString("device")));pos=p;data=d;}
 static void receive(LabNetwork.Panel p){var mc=Minecraft.getInstance();if(p.open())mc.setScreen(new GridScreen(p.pos(),p.data()));else if(mc.screen instanceof GridScreen s&&s.pos.equals(p.pos())){s.data=p.data();s.controls();}}
 private static Component tr(String s){return Component.translatable("ied.grid."+s);}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
 @Override protected void init(){
   x=(width-W)/2;y=(height-H)/2;clearWidgets();
   addRenderableWidget(Button.builder(tr("overview"),b->{info=false;init();}).bounds(x+9,y+27,120,18).build()).active=info;
   addRenderableWidget(Button.builder(tr("help"),b->{info=true;init();}).bounds(x+137,y+27,80,18).build()).active=!info;
   addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+225,y+27,82,18).build());
   setting=null;open=close=reset=null;
   if(!info&&data.getBoolean("switching")){
     setting=new EditBox(font,x+9,y+182,80,19,tr("limit"));setting.setMaxLength(12);setting.setValue(String.format(Locale.ROOT,"%.0f",data.getDouble("limit")));setting.setEditable(data.getBoolean("editable")&&data.getBoolean("protection"));addRenderableWidget(setting);
     open=addRenderableWidget(Button.builder(tr("open"),b->command(false,false)).bounds(x+98,y+182,65,19).build());
     close=addRenderableWidget(Button.builder(tr("close_contact"),b->command(true,false)).bounds(x+169,y+182,65,19).build());
     reset=addRenderableWidget(Button.builder(tr("reset"),b->command(false,true)).bounds(x+240,y+182,66,19).build());
   }
   controls();
 }
 private void controls(){if(open==null)return;boolean e=data.getBoolean("editable");open.active=e;close.active=e&&!data.getBoolean("tripped");reset.active=e&&data.getBoolean("protection")&&!data.getBoolean("failed");}
 private void command(boolean state,boolean reset){try{double v=Double.parseDouble(setting.getValue().replace(',','.'));if(!Double.isFinite(v))return;var t=new CompoundTag();t.putDouble("limit",v);t.putBoolean("closed",state);t.putBoolean("reset",reset);LabNetwork.request(pos,true,t);}catch(NumberFormatException ignored){}}
 private void text(GuiGraphics g,String t,int a,int b,int c){g.drawString(font,t,x+a,y+b,c,false);}
 private String n(String k,String unit){return data.getBoolean("measured")?String.format(Locale.ROOT,"%.3f %s",data.getDouble(k),unit):"--";}
 private String val(String k){return String.format(Locale.ROOT,"%.2f",data.getDouble(k));}
 private void line(GuiGraphics g,int x0,int y0,int x1,int y1,int c){int dx=Math.abs(x1-x0),dy=-Math.abs(y1-y0),sx=x0<x1?1:-1,sy=y0<y1?1:-1,e=dx+dy;while(true){g.fill(x+x0,y+y0,x+x0+2,y+y0+2,c);if(x0==x1&&y0==y1)break;int z=e*2;if(z>=dy){e+=dy;x0+=sx;}if(z<=dx){e+=dx;y0+=sy;}}}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
   renderBackground(g);g.fill(x-2,y-2,x+W+2,y+H+2,0xff879497);g.fill(x,y,x+W,y+H,0xff293438);g.fill(x+2,y+2,x+W-2,y+23,0xff465459);
   for(int a:new int[]{4,W-7})for(int b:new int[]{4,H-7})g.fill(x+a,y+b,x+a+3,y+b+3,0xffa8b0a9);
   text(g,title.getString(),10,8,TEXT);
   if(info){int yy=54;for(var line:font.split(tr("help."+data.getString("device")),296)){g.drawString(font,line,x+10,y+yy,TEXT,false);yy+=12;}
     yy+=8;for(var line:font.split(tr("prototype"),296)){g.drawString(font,line,x+10,y+yy,AMBER,false);yy+=11;}
   }else{
     g.fill(x+9,y+51,x+145,y+133,0xff101e23);g.fill(x+153,y+51,x+307,y+133,0xff101c19);
     boolean arc=data.getBoolean("arc"),closed=data.getBoolean("switching")?data.getBoolean("closed"):data.getBoolean("conducting"),trip=data.getBoolean("tripped");
     String id=data.getString("device");boolean instrument=id.contains("transformer"),arrester=id.equals("hv_arrester");
     String st=data.getBoolean("failed")?"DAMAGED":trip?(data.getString("device").equals("industrial_fuse")?"BLOWN":"TRIPPED"):arc?"ARC":instrument?"MEASURING":arrester?(closed?"CLAMPING":"STANDBY"):closed?"CONDUCTING":data.getBoolean("requested")?"CLOSING":data.getBoolean("switching")?"OPEN":"IDLE";
     text(g,st,17,59,trip||arc?RED:closed?GREEN:AMBER);
     line(g,18,99,53,99,0xffb9a579);line(g,99,99,136,99,0xffb9a579);
     g.fill(x+50,y+96,x+57,y+103,AMBER);g.fill(x+96,y+96,x+103,y+103,AMBER);
     line(g,55,99,closed?97:88,closed?99:80,closed?GREEN:AMBER);
     if(arc){line(g,88,80,95,88,0xffc6f3ff);line(g,95,88,92,92,0xffe8faff);line(g,92,92,99,99,0xffd4f1ff);}
     if(id.equals("industrial_fuse")){g.fill(x+17,y+80,x+138,y+111,0xff101e23);line(g,18,95,49,95,AMBER);line(g,105,95,136,95,AMBER);g.fill(x+49,y+88,x+105,y+103,GRAY);g.fill(x+52,y+91,x+102,y+100,0xff101e23);if(!trip)line(g,52,95,102,95,GREEN);else{line(g,52,95,70,95,RED);line(g,85,95,102,95,RED);}}
     else if(id.contains("transformer")){g.fill(x+17,y+80,x+138,y+111,0xff101e23);for(int j=0;j<4;j++){int xx=28+j*11;line(g,xx,95,xx+5,85,AMBER);line(g,xx+5,85,xx+11,95,AMBER);xx=85+j*11;line(g,xx,95,xx+5,85,GREEN);line(g,xx+5,85,xx+11,95,GREEN);}line(g,76,81,76,108,GRAY);line(g,80,81,80,108,GRAY);}
     else if(id.contains("ground_rod")||id.contains("earth_mesh")){g.fill(x+17,y+80,x+138,y+111,0xff101e23);line(g,77,80,77,95,AMBER);line(g,57,95,97,95,GREEN);line(g,63,100,91,100,GREEN);line(g,70,105,84,105,GREEN);}
     else if(id.contains("busbar")){g.fill(x+17,y+80,x+138,y+111,0xff101e23);line(g,19,95,136,95,AMBER);if(id.contains("junction"))line(g,77,81,77,109,AMBER);}
     text(g,instrument?"P1/P2":"A",18,111,GRAY);text(g,instrument?"S1/S2":arrester?"GND":"B",instrument?106:arrester?111:130,111,GRAY);
     text(g,"ΔV "+n("vrms","V"),160,58,GREEN);text(g,"I "+n("irms","A"),160,72,GREEN);
     text(g,"P "+n("watts","W"),160,86,TEXT);double hz=data.getDouble("frequency");text(g,"f "+(!data.getBoolean("measured")||!Double.isFinite(hz)?"--":hz==0?"DC":String.format(Locale.ROOT,"%.2f Hz",hz)),160,100,TEXT);
     text(g,"E "+val("loss")+" J",160,114,TEXT);
     text(g,"U class "+String.format(Locale.ROOT,"%.1f kV",data.getDouble("voltage")/1000),10,141,GRAY);
     text(g,"I nom "+val("rating")+" A",160,141,GRAY);
     if(instrument)text(g,data.getBoolean("aux")?"SEC "+val("auxV")+" V | "+val("auxI")+" A":"SEC -- | --",10,155,GREEN);
     else if(id.equals("industrial_fuse"))text(g,"Thermal load "+String.format(Locale.ROOT,"%.1f%%",100*data.getDouble("stress"))+(trip?" | Replace fuse":""),10,155,trip?RED:GRAY);
     else text(g,"Heat index "+val("heat")+" | trip "+val("stress"),10,155,GRAY);
     if(setting!=null)text(g,tr("limit").getString(),10,170,GRAY);
     else if(instrument)text(g,id.equals("hv_current_transformer")?"CT 100:1 (current)":"VT 100:1 (voltage)",10,170,GRAY);
     else text(g,"U peak "+val("peak")+" V",10,170,GRAY);
     if(data.getString("device").equals("hv_ground_rod"))text(g,data.getBoolean("earth")?"EARTH CONTACT":"NO EARTH CONTACT",10,182,AMBER);
     text(g,tr("game_rating").getString(),10,211,GRAY);
   }
   super.render(g,mx,my,pt);
 }
}
