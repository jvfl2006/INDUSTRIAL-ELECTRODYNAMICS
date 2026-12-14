package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
/** Seven-tab operator panel. All commands remain server-authorized. */
final class LeviathanStructureScreen extends Screen{
 private final BlockPos pos;private CompoundTag data;private int x,y,w,h,tab,ticks,age;
 private final Map<String,EditBox> fields=new LinkedHashMap<>();
 private final List<Button> controls=new ArrayList<>();private Button form,release,apply,service,maintenance,brake,vent,inletVent;
 private String mode="STOP",grade="SPENT";private boolean reset;
 private static final String[] TABS={"overview","control","steam","shaft","structure_tab","service_tab","history_tab"};
 private LeviathanStructureScreen(BlockPos p,CompoundTag d){super(Component.literal("LVT-1700 | LEVIATHAN"));pos=p;data=d;mode=d.getString("mode");grade=d.getString("targetGrade");}
 static void receive(LabNetwork.Panel p){var mc=Minecraft.getInstance();if(p.open())mc.setScreen(new LeviathanStructureScreen(p.pos(),p.data()));else if(mc.screen instanceof LeviathanStructureScreen s&&s.pos.equals(p.pos())&&s.data.getUUID("token").equals(p.data().getUUID("token"))){s.data=p.data();s.age=0;s.refresh();}}
 private static Component tr(String k){return Component.translatable("ied.leviathan.ui."+k);}
 private Button button(String k,int a,int b,int ww,Runnable action){return addRenderableWidget(Button.builder(tr(k),q->action.run()).bounds(a,b,ww,18).build());}
 void fixtureTab(int t){changeTab(t);}
 private void changeTab(int t){tab=t;rebuildWidgets();}
 @Override protected void init(){
  w=Math.min(362,width-12);h=Math.min(260,height-12);x=(width-w)/2;y=(height-h)/2;
  fields.clear();controls.clear();form=release=apply=service=maintenance=brake=vent=inletVent=null;
  for(int i=0;i<TABS.length;i++){final int t=i;int a=x+6+i*(w-12)/7,b=x+6+(i+1)*(w-12)/7;var bt=button(TABS[i],a,y+26,b-a-1,()->changeTab(t));bt.active=i!=tab;}
  int bottom=y+h-23,half=(w-18)/2;
  switch(tab){
   case 1->{
    String[] modes={"STOP","MANUAL","SPEED","TRIP"};String[] grades={"SUPER","DENSE","NORMAL","SPENT"};
    var m=Button.builder(Component.literal(mode),b->{mode=modes[(Arrays.asList(modes).indexOf(mode)+1)%modes.length];b.setMessage(Component.literal(mode));}).bounds(x+8,y+51,half,18).build();controls.add(addRenderableWidget(m));
    var g=Button.builder(Component.literal(grade),b->{grade=grades[(Arrays.asList(grades).indexOf(grade)+1)%grades.length];b.setMessage(Component.literal(grade));}).bounds(x+10+half,y+51,half,18).build();controls.add(addRenderableWidget(g));
    String[] keys={"targetRpm","manualOpening","kp","ki","ramp"};for(int i=0;i<keys.length;i++){String k=keys[i];int a=x+8+(i%2)*(half+2),b=y+85+(i/2)*30;var f=new EditBox(font,a,b,half-1,17,tr(k));f.setMaxLength(14);f.setValue(Double.toString(data.getDouble(k)));fields.put(k,addRenderableWidget(f));}
    apply=button("apply",x+8,bottom,half,()->sendApply(false));controls.add(apply);controls.add(button("reset_apply",x+10+half,bottom,half,()->sendApply(true)));
   }
   case 2->{inletVent=button("vent_inlet",x+8,bottom-21,w-16,()->send("ventInlet"));vent=button("vent_exhaust",x+8,bottom,w-16,()->send("ventExhaust"));}
   case 4->{form=button("form",x+8,bottom,half,()->send("form"));release=button("release",x+10+half,bottom,half,()->{send("release");onClose();});}
   case 5->{maintenance=button("maintenance_toggle",x+8,y+h-45,half,()->send("maintenance"));service=button("service",x+10+half,y+h-45,half,()->send("service"));controls.add(button("reset_fault",x+8,bottom,half,()->send("resetFault")));controls.add(button("return_inlet",x+10+half,bottom,half,()->send("returnInlet")));}
   case 0->{controls.add(button("trip",x+8,bottom,half,()->send("trip")));}
  }
  if(tab==3){String[] bodies={"","hp_ip","lp_a","lp_b","lp_c","all"};var bt=Button.builder(tr("cutaway"),b->{var id=data.getUUID("token");String old=LeviathanMeshRenderer.inspection(id);String next=bodies[(Arrays.asList(bodies).indexOf(old)+1)%bodies.length];LeviathanMeshRenderer.setInspection(id,next);b.setMessage(Component.literal(tr("cutaway").getString()+": "+(next.isEmpty()?"OFF":next)));}).bounds(x+8,bottom,half,18).build();addRenderableWidget(bt);
   brake=Button.builder(brakeLabel(),b->{send("shaftBrake");}).bounds(x+8,bottom-41,w-16,18).build();addRenderableWidget(brake);
   var qualityButton=Button.builder(qualityLabel(),b->{LeviathanClientQuality.cycle();b.setMessage(qualityLabel());}).bounds(x+10+half,bottom,half,18).build();
   qualityButton.active=!LeviathanClientQuality.locked();addRenderableWidget(qualityButton);
   addRenderableWidget(Button.builder(terrainLabel(),b->{LeviathanTerrainRenderer.toggle();b.setMessage(terrainLabel());}).bounds(x+8,bottom-21,w-16,18).build());}
  refresh();
 }
 private Component brakeLabel(){return Component.literal("Freio do eixo: "+(data.getBoolean("shaftBrake")?"ACIONADO":"SOLTO"));}
 private static Component terrainLabel(){return Component.literal("Renderer: "+(LeviathanTerrainRenderer.enabled()?"Terrain (experimental)":"Original"));}
 private static Component qualityLabel(){return Component.translatable("ied.leviathan.ui.quality."+LeviathanClientQuality.get().name().toLowerCase(Locale.ROOT));}
 private void refresh(){boolean edit=age<100&&data.getBoolean("editable");for(var b:controls)b.active=edit;
  if(form!=null)form.active=edit&&!data.getBoolean("formed");
  if(release!=null)release.active=edit&&data.getBoolean("formed");
  if(tab==1){boolean run=edit&&data.getBoolean("formed")&&data.getBoolean("ready")&&data.getBoolean("available")&&!data.getBoolean("maintenance");for(var b:controls)b.active=run;for(var f:fields.values())f.setEditable(run);}
  if(maintenance!=null)maintenance.active=edit&&data.getBoolean("formed")&&data.getBoolean("ready")&&(data.getBoolean("maintenance")||data.getBoolean("canMaintain"));
  if(service!=null)service.active=edit&&data.getBoolean("maintenance")&&data.getBoolean("canMaintain");
  if(brake!=null){brake.active=edit&&data.getBoolean("formed")&&data.getBoolean("ready")&&data.getBoolean("available")&&!data.getBoolean("maintenance");brake.setMessage(brakeLabel());}
  // Venting must remain possible while tripped, faulted or otherwise offline.
  if(vent!=null){
   boolean running=data.getBoolean("venting");
   vent.active=edit&&data.getBoolean("formed")&&data.getInt("exhaustMb")>0&&!running;
   vent.setMessage(running
     ?Component.translatable("ied.leviathan.ui.venting_exhaust",Math.max(1,(data.getInt("ventRemaining")+19)/20))
     :tr("vent_exhaust"));
  }
  if(inletVent!=null){
   boolean running=data.getBoolean("inletVenting");
   inletVent.active=edit&&data.getBoolean("formed")&&data.getInt("inletMb")>0&&!running;
   inletVent.setMessage(running
     ?Component.translatable("ied.leviathan.ui.venting_inlet",Math.max(1,(data.getInt("inletVentRemaining")+19)/20))
     :tr("vent_inlet"));
  }
 }
 private CompoundTag command(String a){var n=new CompoundTag();n.putUUID("token",data.getUUID("token"));n.putString("action",a);return n;}
 private void send(String a){LabNetwork.request(pos,true,command(a));}
 private void sendApply(boolean resetTrip){try{var n=command("apply");for(var e:fields.entrySet()){double v=Double.parseDouble(e.getValue().getValue().replace(',','.'));if(!Double.isFinite(v))return;n.putDouble(e.getKey(),v);}n.putString("mode",mode);n.putString("targetGrade",grade);n.putBoolean("resetTrip",resetTrip);LabNetwork.request(pos,true,n);}catch(NumberFormatException ignored){}}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());age++;refresh();}
 private void line(GuiGraphics g,String key,String value,int yy){String label=Component.translatable("ied.leviathan.ui."+key,"").getString().strip();g.drawString(font,font.plainSubstrByWidth(label,w/2-14),x+9,yy,0xff9db3c5,false);g.drawString(font,font.plainSubstrByWidth(value,w/2-8),x+w/2,yy,0xffe2f0f8,false);}
 private String num(String k,String unit,double div){return data.contains(k)?String.format(Locale.ROOT,"%.2f %s",data.getDouble(k)/div,unit):"—";}
 private void tank(GuiGraphics g,String key,int yy){long value=data.getInt(key+"Mb"),cap=Math.max(1,data.getInt(key+"Capacity"));line(g,key,value+" / "+cap+" mB",yy);g.fill(x+9,yy+12,x+w-9,yy+18,0xff40515e);g.fill(x+9,yy+12,x+9+(int)((w-18)*Math.min(1,value/(double)cap)),yy+18,0xff4ba8bf);}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
  renderBackground(g);g.fill(x,y,x+w,y+h,0xff152430);g.fill(x,y,x+w,y+24,0xff344c60);g.drawString(font,title,x+9,y+8,0xffdcecf7,false);
  String status=age>=100?tr("stale").getString():data.getBoolean("maintenance")?tr("maintenance_toggle").getString():!data.getBoolean("formed")?tr("unformed").getString():!data.getBoolean("available")?tr("offline").getString():data.getString("status");
  int a=y+53;
  switch(tab){
   case 0->{line(g,"status",status,a);line(g,"rpm",num("rpm","RPM",1),a+16);line(g,"power",num("outputW","MW",1e6),a+32);line(g,"opening",num("opening","",1),a+48);line(g,"kinetic",num("kineticJ","MJ",1e6),a+64);line(g,"fault",data.getString("fault"),a+80);tank(g,"inlet",a+96);}
   case 1->{String[] keys={"targetRpm","manualOpening","kp","ki","ramp"};int half=(w-18)/2;for(int i=0;i<keys.length;i++)g.drawString(font,tr(keys[i]),x+8+(i%2)*(half+2),y+75+(i/2)*30,0xffb7cbd9,false);}
   case 2->{tank(g,"inlet",a);tank(g,"exhaust",a+25);line(g,"inletGrade",data.getString("inletGrade"),a+50);line(g,"exhaustGrade",data.getString("targetGrade"),a+64);line(g,"inletPa",num("inletPa","MPa",1e6),a+78);line(g,"exhaustPa",num("exhaustPa","MPa",1e6),a+92);line(g,"inletK",num("inletK","K",1),a+106);line(g,"exhaustK",num("exhaustK","K",1),a+120);line(g,"inletH",num("inletH","kJ/kg",1000),a+134);line(g,"exhaustH",num("exhaustH","kJ/kg",1000),a+148);}
   case 3->{line(g,"rpm",num("rpm","RPM",1),a);line(g,"torque",num("availableTorque","kN m",1000),a+16);line(g,"inertia",num("inertia","kg m²",1),a+32);line(g,"kinetic",num("kineticJ","MJ",1e6),a+48);line(g,"delivered",num("deliveredJ","MJ",1e6),a+64);line(g,"rejected",num("rejectedJ","MJ",1e6),a+80);line(g,"exhaust_energy",num("exhaustJ","MJ",1e6),a+96);line(g,"brake",data.getBoolean("shaftBrake")?"ACIONADO":"SOLTO",a+113);}
   case 4->{line(g,"status",status,a);for(int i=0;i<5;i++){String k=new String[]{"present","missing","wrong","unloaded","obstructions"}[i];line(g,k,Integer.toString(data.getInt(k)),a+16+i*15);}line(g,"ready",Boolean.toString(data.getBoolean("ready")),a+96);var list=data.getList("unresolved",10);for(int i=0;i<Math.min(3,list.size());i++){var r=list.getCompound(i);String s=r.getString("part")+"  "+r.getInt("x")+", "+r.getInt("y")+", "+r.getInt("z");g.drawString(font,font.plainSubstrByWidth(s,w-18),x+9,a+110+i*11,0xffedc994,false);}}
   case 5->{line(g,"bearing",num("bearingK","K",1),a);line(g,"wear",num("wear","",1),a+16);line(g,"hours",String.format(Locale.ROOT,"%.2f h",data.getLong("operatingTicks")/72000.0),a+32);line(g,"fault",data.getString("fault"),a+48);line(g,"return_inlet",Boolean.toString(data.getBoolean("returnInlet")),a+60);g.drawString(font,font.plainSubstrByWidth(tr("maintenance_note").getString(),w-16),x+8,a+76,0xffe9bf78,false);}
   case 6->{var series=data.getList("history",10);int left=x+10,right=x+w-10,top=a+18,bot=y+h-15;g.fill(left,top,right,bot,0xff233b49);g.drawString(font,tr("history_legend"),left,a,0xffc4dfed,false);double maxW=1;for(int i=0;i<series.size();i++)maxW=Math.max(maxW,series.getCompound(i).getDouble("w"));for(int i=0;i<series.size();i++){var v=series.getCompound(i);int px=left+i*Math.max(1,(right-left-2))/Math.max(1,series.size()-1);int ry=bot-1-(int)((bot-top-2)*Math.min(1,v.getDouble("rpm")/1800));int wy=bot-1-(int)((bot-top-2)*Math.min(1,v.getDouble("w")/maxW));g.fill(px,ry,px+2,ry+2,0xff6fdbd0);g.fill(px,wy,px+2,wy+2,0xfff3bd67);}}
  }
  super.render(g,mx,my,pt);
 }
}
