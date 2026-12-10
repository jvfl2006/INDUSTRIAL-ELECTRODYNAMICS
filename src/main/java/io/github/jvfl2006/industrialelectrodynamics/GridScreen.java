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
   addRenderableWidget(Button.builder(tr("overview"),b->{info=false;init();}).bounds(x+9,y+27,75,18).build()).active=info;
   addRenderableWidget(Button.builder(Component.translatable("ied.education.grid_ui.diagnostics"),b->{info=true;init();}).bounds(x+88,y+27,84,18).build()).active=!info;
   addRenderableWidget(Button.builder(Component.translatable("ied.settings.short"),b->minecraft.setScreen(new IedSettingsScreen(this))).bounds(x+176,y+27,76,18).build());
   addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+256,y+27,51,18).build());
   setting=null;open=close=reset=null;
   if(!info&&data.getBoolean("switching")){
     setting=new EditBox(font,x+9,y+182,80,19,tr("limit"));setting.setMaxLength(12);setting.setValue(String.format(Locale.ROOT,"%.0f",data.getDouble("limit")));setting.setEditable(data.getBoolean("editable")&&data.getBoolean("protection"));addRenderableWidget(setting);
     open=addRenderableWidget(Button.builder(data.getString("device").contains("relay")?Component.translatable("ied.education.grid_ui.disarm"):tr("open"),b->command(false,false)).bounds(x+98,y+182,65,19).build());
     close=addRenderableWidget(Button.builder(data.getString("device").contains("relay")?Component.translatable("ied.education.grid_ui.arm"):tr("close_contact"),b->command(true,false)).bounds(x+169,y+182,65,19).build());
     reset=addRenderableWidget(Button.builder(tr("reset"),b->command(false,true)).bounds(x+240,y+182,66,19).build());
   }
   controls();
 }
 private void controls(){if(open==null)return;boolean e=data.getBoolean("editable");open.active=e;close.active=e&&!data.getBoolean("tripped");reset.active=e&&data.getBoolean("protection")&&!data.getBoolean("failed");}
 private void command(boolean state,boolean reset){try{double v=Double.parseDouble(setting.getValue().replace(',','.'));if(!Double.isFinite(v))return;var t=new CompoundTag();t.putDouble("limit",v);t.putBoolean("closed",state);t.putBoolean("reset",reset);LabNetwork.request(pos,true,t);}catch(NumberFormatException ignored){}}
 private void text(GuiGraphics g,String t,int a,int b,int c){
   String key="ied.education.grid_ui."+t.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","_");
   if(net.minecraft.locale.Language.getInstance().has(key))t=Component.translatable(key).getString();
   g.drawString(font,t,x+a,y+b,c,false);
 }
 private String n(String k,String unit){return data.getBoolean("measured")?String.format(Locale.ROOT,"%.3f %s",data.getDouble(k),unit):"--";}
 private String val(String k){return String.format(Locale.ROOT,"%.2f",data.getDouble(k));}
 private void line(GuiGraphics g,int x0,int y0,int x1,int y1,int c){int dx=Math.abs(x1-x0),dy=-Math.abs(y1-y0),sx=x0<x1?1:-1,sy=y0<y1?1:-1,e=dx+dy;while(true){g.fill(x+x0,y+y0,x+x0+2,y+y0+2,c);if(x0==x1&&y0==y1)break;int z=e*2;if(z>=dy){e+=dy;x0+=sx;}if(z<=dx){e+=dx;y0+=sy;}}}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
   renderBackground(g);g.fill(x-2,y-2,x+W+2,y+H+2,0xff879497);g.fill(x,y,x+W,y+H,0xff293438);g.fill(x+2,y+2,x+W-2,y+23,0xff465459);
   for(int a:new int[]{4,W-7})for(int b:new int[]{4,H-7})g.fill(x+a,y+b,x+a+3,y+b+3,0xffa8b0a9);
   var cls=EducationGuide.acClass(data.getString("device"));
   text(g,font.plainSubstrByWidth(title.getString(),cls==null?W-20:W-72),10,8,TEXT);
   if(cls!=null){g.fill(x+W-61,y+4,x+W-5,y+20,0xff16242b);g.drawCenteredString(font,cls.label,x+W-33,y+8,0xff000000|cls.color);}
   if(info)diagnostics(g);else overview(g);
   super.render(g,mx,my,pt);
 }

 boolean graphicalFixtureDivider(){return NativePreviewPolicy.clientSmokeEnabled()&&data.getString("device").equals(GridKind.UHV_DIVIDER.id)&&data.getDouble("dividerRatio")==1000;}
 private static String ui(String key,Object... args){return Component.translatable("ied.education.grid_ui."+key,args).getString();}
 private String units(double v,String u){return EngineeringDisplay.quantity(v,u);}
 private String read(String k,String u,boolean m){return m?units(data.getDouble(k),u):"--";}
 private String hz(){double f=data.getDouble("frequency");return !data.getBoolean("measured")||!Double.isFinite(f)?"--":f==0?"DC":units(f,"Hz");}
 private void panel(GuiGraphics g,int a,int b,int w,int h){g.fill(x+a,y+b,x+a+w,y+b+h,0xff101e23);}
 private void metric(GuiGraphics g,String label,String value,int a,int b,int c){text(g,label,a,b,GRAY);text(g,value,a,b+13,c);}
 private void bar(GuiGraphics g,int a,int b,int w,double ratio,int color){g.fill(x+a,y+b,x+a+w,y+b+6,0xff536063);g.fill(x+a,y+b,x+a+(int)(w*Math.max(0,Math.min(1,ratio))),y+b+6,color);}
 private void status(GuiGraphics g,String s,int c){g.fill(x+12,y+54,x+18,y+60,c);text(g,s,23,53,c);}
 private void coil(GuiGraphics g,int a,int b,int c){for(int j=0;j<4;j++){int yy=b+j*8;line(g,a,yy,a+6,yy+4,c);line(g,a+6,yy+4,a,yy+8,c);}}
 private void overview(GuiGraphics g){
   String id=data.getString("device");boolean m=data.getBoolean("measured"),trip=data.getBoolean("tripped"),failed=data.getBoolean("failed"),closed=data.getBoolean("closed"),arc=data.getBoolean("arc"),armed=data.getBoolean("requested");
   boolean ct=id.endsWith("_current_transformer"),pt=id.endsWith("_voltage_transformer");
   if(id.equals(GridKind.UHV_DIVIDER.id)){
     boolean input=data.getBoolean("primaryMeasured"), output=data.getBoolean("aux");
     status(g,Component.translatable(failed?"ied.divider.failed":input?"ied.divider.measuring":"ied.divider.awaiting").getString(),failed?RED:input?GREEN:AMBER);
     metric(g,Component.translatable("ied.divider.input").getString(),read("primaryV","V",input),14,81,AMBER);
     metric(g,Component.translatable("ied.divider.output").getString(),read("auxV","V",output),164,81,GREEN);
     text(g,Component.translatable("ied.divider.ratio",(int)data.getDouble("dividerRatio")).getString(),14,120,TEXT);
     text(g,Component.translatable("ied.divider.common_return").getString(),14,140,GRAY);
     text(g,Component.translatable("ied.divider.loss",units(data.getDouble("loss"),"J")).getString(),14,167,TEXT);
     return;
   }
   if(ct||pt){
     status(g,m?"MEASURING":"AWAITING SAMPLE",m?GREEN:AMBER);panel(g,10,67,296,76);
     if(ct){line(g,22,88,294,88,AMBER);g.fill(x+138,y+73,x+178,y+77,GRAY);g.fill(x+138,y+100,x+178,y+104,GRAY);g.fill(x+138,y+77,x+142,y+100,GRAY);g.fill(x+174,y+77,x+178,y+100,GRAY);for(int j=0;j<5;j++){int xx=140+j*8;line(g,xx,100,xx+3,111,GREEN);}line(g,140,111,118,126,GREEN);line(g,175,111,197,126,GREEN);text(g,"P1",22,73,AMBER);text(g,"P2",278,73,AMBER);text(g,"S1",105,128,GREEN);text(g,"S2",198,128,GREEN);}
     else{line(g,42,79,105,79,AMBER);line(g,105,79,105,91,AMBER);coil(g,105,91,AMBER);line(g,105,123,42,123,AMBER);line(g,158,83,158,125,GRAY);line(g,165,83,165,125,GRAY);coil(g,203,91,GREEN);line(g,203,91,203,79,GREEN);line(g,203,79,274,79,GREEN);line(g,203,123,274,123,GREEN);text(g,"P1",22,75,AMBER);text(g,"P2",22,119,AMBER);text(g,"S1",279,75,GREEN);text(g,"S2",279,119,GREEN);}
     metric(g,ct?"PRIMARY CURRENT":"PRIMARY VOLTAGE",ct?read("irms","A",m):read("primaryV","V",data.getBoolean("primaryMeasured")),14,150,AMBER);
     metric(g,ct?"SECONDARY CURRENT":"SECONDARY VOLTAGE",ct?read("auxI","A",data.getBoolean("secondaryMeasured")):read("auxV","V",data.getBoolean("aux")),164,150,GREEN);
     text(g,"Nominal ratio 100:1",14,182,TEXT);text(g,"f "+hz(),164,182,TEXT);text(g,ct?"Internal burden: 1 ohm":"Secondary voltage measurement",14,199,GRAY);return;
   }
   if(id.endsWith("_arrester")){
     status(g,failed?"FAILED":data.getBoolean("conducting")?"CLAMPING":"STANDBY",failed?RED:data.getBoolean("conducting")?AMBER:GREEN);
     panel(g,10,67,92,125);line(g,55,73,55,91,AMBER);g.fill(x+43,y+91,x+67,y+140,GRAY);g.fill(x+46,y+94,x+64,y+137,0xff293438);line(g,38,143,72,88,AMBER);line(g,55,140,55,164,GREEN);line(g,38,164,72,164,GREEN);line(g,43,169,67,169,GREEN);line(g,49,174,61,174,GREEN);
     metric(g,"TERMINAL VOLTAGE",read("vrms","V",m),113,70,AMBER);metric(g,"DISCHARGE CURRENT",read("irms","A",m),113,99,GREEN);metric(g,"KNEE (PEAK)",units(data.getDouble("clampKnee"),"V"),113,128,TEXT);metric(g,"ABSORBED ENERGY",units(data.getDouble("loss"),"J"),113,157,TEXT);bar(g,113,185,186,data.getDouble("loss")/Math.max(1,data.getDouble("energyLimit")),failed?RED:AMBER);return;
   }
   if(id.equals("hv_ground_rod")||id.equals("earth_mesh")){
     boolean rod=id.equals("hv_ground_rod"),earth=data.getBoolean("earth");status(g,rod?(earth?"EARTH CONTACT":"NO EARTH CONTACT"):"GROUNDING MESH",rod&&!earth?RED:GREEN);
     panel(g,10,67,114,127);g.fill(x+14,y+103,x+120,y+190,0xff594b39);g.fill(x+14,y+103,x+120,y+110,0xff61794d);line(g,66,75,66,179,AMBER);for(int j=0;j<3;j++)line(g,21+j*10,164-j*14,112-j*10,164-j*14,0xff83a9b9);
     metric(g,rod?"EFFECTIVE EARTH R":"MESH BRANCH CURRENT",rod?(earth?units(data.getDouble("earthResistance"),"ohm"):"OPEN"):read("irms","A",m),136,73,GREEN);metric(g,"CURRENT",read("irms","A",m),136,104,TEXT);
     if(rod){text(g,"SOIL CONTACT QUALITY",136,138,GRAY);bar(g,136,151,161,data.getDouble("earthQuality"),earth?GREEN:RED);}text(g,"f "+hz(),136,173,TEXT);return;
   }
   if(id.contains("relay")){
     boolean pilot=id.equals("hv_pilot_relay");status(g,failed?"DAMAGED":trip?"TRIPPED":armed?"ARMED":"DISARMED",failed||trip?RED:armed?GREEN:AMBER);
     if(pilot){panel(g,10,67,296,45);text(g,"CT INPUT",19,77,GRAY);text(g,"RELAY",140,77,AMBER);text(g,"BREAKER",239,77,GRAY);line(g,72,94,132,94,GRAY);line(g,179,94,235,94,GRAY);text(g,data.getBoolean("pilotAvailable")?(data.getBoolean("pilotTripped")?"TRIPPED":data.getBoolean("pilotClosed")?"CLOSED":"OPEN"):"NO LINK",236,98,data.getBoolean("pilotTripped")?RED:GREEN);text(g,data.contains("pilotTarget")?data.getString("pilotTarget"):"No breaker linked",14,118,GRAY);}
     else{panel(g,10,67,296,52);metric(g,"MEASURED CURRENT",read("irms","A",m),18,76,GREEN);metric(g,"PICKUP",units(data.getDouble("limit"),"A"),174,76,AMBER);}
     if(pilot)text(g,ui("relay_pickup_value",read("irms","A",m),units(data.getDouble("limit"),"A")),14,132,TEXT);
     text(g,"PROTECTION PROGRESS",14,148,GRAY);bar(g,14,160,288,data.getDouble("stress")/.3,trip?RED:AMBER);text(g,"Pickup (A)",10,170,GRAY);return;
   }
   if(id.contains("insulator")||id.contains("bushing")||id.contains("anchor")||id.contains("suspension")){
     boolean bush=id.contains("bushing"),horizontal=id.contains("anchor"),susp=id.contains("suspension");status(g,arc?"FLASHOVER":data.getDouble("insulationWear")>.2?"INSULATION WORN":"INSULATION MONITOR",arc?RED:GREEN);panel(g,10,67,111,125);
     if(horizontal){line(g,21,128,110,128,GRAY);for(int j=0;j<8;j++)line(g,30+j*10,115,30+j*10,141,0xffb7b5a2);g.fill(x+99,y+124,x+113,y+132,AMBER);}
     else{line(g,65,79,65,174,bush?AMBER:GRAY);for(int j=0;j<8;j++)line(g,42,88+j*10,88,88+j*10,susp?0xff76ac9a:0xffb7b5a2);if(bush){line(g,24,128,106,128,GRAY);g.fill(x+60,y+174,x+70,y+181,AMBER);}else if(!susp)line(g,35,177,95,177,GRAY);g.fill(x+60,y+(susp?173:73),x+70,y+(susp?181:81),AMBER);}
     metric(g,"INSULATION CLASS",units(data.getDouble("voltage"),"V"),133,71,TEXT);metric(g,bush?"PASS THROUGH CURRENT":"CONDUCTOR CURRENT",read("irms","A",m),133,101,GREEN);text(g,"DIELECTRIC CONDITION",133,134,GRAY);bar(g,133,147,166,1-data.getDouble("insulationWear"),GREEN);text(g,data.getBoolean("weatherWet")?"SURFACE: WET":"SURFACE: DRY",133,169,AMBER);return;
   }
   status(g,failed?"DAMAGED":trip?(id.equals("industrial_fuse")?"BLOWN":"TRIPPED"):arc?"ARC":closed?"CLOSED":data.getBoolean("conducting")?"CONDUCTING":"OPEN",failed||trip||arc?RED:closed?GREEN:AMBER);
   panel(g,10,67,137,76);panel(g,154,67,152,76);line(g,18,105,53,105,AMBER);line(g,99,105,136,105,AMBER);
   if(id.equals("industrial_fuse")){g.fill(x+53,y+97,x+99,y+113,GRAY);g.fill(x+56,y+100,x+96,y+110,0xff101e23);if(!trip)line(g,56,105,96,105,GREEN);else{line(g,56,105,70,105,RED);line(g,83,105,96,105,RED);}}
   else if(id.contains("busbar")||id.contains("terminal")||id.contains("junction")){line(g,53,105,99,105,AMBER);if(id.contains("junction"))line(g,78,82,78,128,AMBER);}
   else{line(g,53,105,closed?99:89,closed?105:83,closed?GREEN:AMBER);if(arc)line(g,89,83,99,105,0xffc6f3ff);}
   text(g,"I "+read("irms","A",m),160,75,GREEN);text(g,"dV "+read("vrms","V",m),160,91,TEXT);text(g,"P "+read("watts","W",m),160,107,TEXT);text(g,"f "+hz(),160,123,TEXT);
   text(g,ui("nominal_class",units(data.getDouble("voltage"),"V")),10,150,GRAY);text(g,ui("rated_current",units(data.getDouble("rating"),"A")),163,150,GRAY);
   if(id.equals("industrial_fuse")){text(g,"Thermal load",10,165,GRAY);bar(g,10,179,296,data.getDouble("stress"),trip?RED:AMBER);}
   else if(setting!=null)text(g,"Pickup / rated current (A)",10,170,GRAY);else text(g,ui("loss_value",units(data.getDouble("loss"),"J")),10,172,TEXT);
 }
 private void diagnostics(GuiGraphics g){
   panel(g,9,51,298,154);boolean m=data.getBoolean("measured");
   text(g,"ELECTRICAL",16,58,AMBER);text(g,"CONDITION",166,58,AMBER);
   text(g,ui("branch_voltage",read("vrms","V",m)),16,75,TEXT);text(g,ui("branch_current",read("irms","A",m)),16,91,TEXT);text(g,"P "+read("watts","W",m),16,107,TEXT);text(g,"f "+hz(),16,123,TEXT);text(g,ui("loss_value",units(data.getDouble("loss"),"J")),16,139,TEXT);
   text(g,ui("heat_index",val("heat")),166,75,TEXT);text(g,ui("wear_value",String.format(Locale.ROOT,"%.1f%%",100*data.getDouble("insulationWear"))),166,91,TEXT);text(g,ui("arc_value",ui(data.getBoolean("arc")?"active":"none")),166,107,TEXT);text(g,ui("stress_value",val("stress")),166,123,TEXT);text(g,ui("nominal_class",units(data.getDouble("voltage"),"V")),166,139,TEXT);
   if(data.contains("dividerRatio")&&data.contains("withstandPeak")){
     text(g,Component.translatable("ied.divider.insulation_rms",units(data.getDouble("insulationRms"),"V")).getString(),16,160,TEXT);
     text(g,Component.translatable("ied.divider.insulation_peak",units(data.getDouble("insulationPeak"),"V"),units(data.getDouble("withstandPeak"),"V")).getString(),16,176,TEXT);
     text(g,Component.translatable("ied.divider.insulation_stress",String.format(Locale.ROOT,"%.1f%%",100*data.getDouble("insulationStress"))).getString(),16,192,TEXT);return;
   }
   if(data.getBoolean("aux"))text(g,ui("secondary_burden",units(data.getDouble("auxV"),"V"),units(data.getDouble("burdenI"),"A")),16,160,GRAY);
   if(data.getBoolean("primaryMeasured"))text(g,ui("primary_terminal",units(data.getDouble("primaryV"),"V")),16,176,GRAY);
   if(data.getBoolean("secondaryMeasured"))text(g,ui("external_secondary",units(data.getDouble("auxI"),"A")),16,192,GRAY);
 }
}
