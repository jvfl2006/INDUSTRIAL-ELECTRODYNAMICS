package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Locale;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Parametric drawing of alternating electrodes and isolated compartments, with live server telemetry. */
final class LeadAcidScreen extends Screen {
 private static final int W=318,H=236,FG=0xffe1e9ef,MUTED=0xff9aadb8,OK=0xff75d6a7,BAD=0xffff8b78;
 private static final String[] LABELS={"Series cells","Parallel strings","Positive plates","Plate width cm","Plate height cm","Thickness mm","Separator mm","Electrolyte %"};
 private final BlockPos pos;private final LeadAcidDesign.Case enclosure;private CompoundTag data;
 private final EditBox[] fields=new EditBox[8];private boolean reversed;private Button apply,polarity;
 private int x,y,ticks;
 private LeadAcidScreen(BlockPos pos,CompoundTag d){super(Component.literal("Lead-acid / design studio"));this.pos=pos;data=d;enclosure=LeadAcidDesign.Case.byId(d.getString("case"));reversed=d.getCompound("design").getBoolean("reversed");}
 static void receive(LabNetwork.Panel p){var mc=Minecraft.getInstance();if(p.open())mc.setScreen(new LeadAcidScreen(p.pos(),p.data()));else if(mc.screen instanceof LeadAcidScreen s&&s.pos.equals(p.pos())){s.data=p.data();s.updateEditable();}}
 private boolean editable(){return data.getBoolean("editable")&&!data.getBoolean("configured")&&!data.getBoolean("invalidLeadSave");}
 private void updateEditable(){if(apply==null)return;apply.active=editable();polarity.active=editable();for(var f:fields)f.setEditable(editable());}
 @Override protected void init(){
  x=(width-W)/2;y=(height-H)/2;var d=data.getCompound("design");
  for(int i=0;i<8;i++){int fx=x+8+(i%2)*77,fy=y+37+(i/2)*28;var f=new EditBox(font,fx,fy,72,15,Component.literal(LABELS[i]));f.setMaxLength(4);f.setValue(Integer.toString(d.getInt(LeadAcidNbt.KEYS[i])));fields[i]=f;addRenderableWidget(f);}
  polarity=addRenderableWidget(Button.builder(Component.literal(reversed?"A - / B +":"A + / B -"),b->{reversed=!reversed;b.setMessage(Component.literal(reversed?"A - / B +":"A + / B -"));}).bounds(x+8,y+145,148,18).build());
  apply=addRenderableWidget(Button.builder(Component.literal("Assemble (empty SOC)"),b->{try{var d0=design();d0.calculate(enclosure);LabNetwork.request(pos,true,LeadAcidNbt.write(d0));}catch(IllegalArgumentException ignored){}}).bounds(x+8,y+166,148,20).build());
  addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(x+249,y+H-22,62,18).build());updateEditable();
 }
 private LeadAcidDesign design(){int[] v=new int[8];for(int i=0;i<8;i++){try{v[i]=Integer.parseInt(fields[i].getValue());}catch(NumberFormatException e){throw new IllegalArgumentException("Enter integer values");}}return new LeadAcidDesign(v[0],v[1],v[2],v[3],v[4],v[5],v[6],v[7],reversed);}
 private String n(double v){return String.format(Locale.ROOT,"%.2f",v);}
 private void draw(GuiGraphics g,String t,int px,int py,int color){g.drawString(font,font.plainSubstrByWidth(t,150),px,py,color,false);}
 @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void render(GuiGraphics g,int mx,int my,float partial){
  renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff62727e);g.fill(x,y,x+W,y+H,0xff202c34);g.fill(x,y,x+W,y+24,0xff3b4c58);
  g.drawString(font,title,x+8,y+8,FG,false);String status=data.getString("state");g.drawString(font,status,x+W-8-font.width(status),y+8,OK,false);
  for(int i=0;i<8;i++)g.drawString(font,LABELS[i],x+8+(i%2)*77,y+27+(i/2)*28,MUTED,false);
  int px=x+166,py=y+30;g.fill(px,py,px+144,py+66,0xff101a20);
  try{
   var d=design();var r=d.calculate(enclosure);var p=r.profile();
   // Cross-section of a single compartment: lead/PbO2 alternating, acid and separators.
   int top=py+11,bottom=py+60,left=px+6,right=px+138;
   g.fill(left,top,right,bottom,0xff55616b);
   int liquid=bottom-(bottom-top)*d.fillPercent()/100;g.fill(left+2,liquid,right-2,bottom-2,0xff527e91);
   int count=Math.min(2*d.positivePlates()+1,31);
   for(int j=0;j<count;j++){int a=left+4+j*(right-left-8)/count,bb=left+4+(j+1)*(right-left-8)/count;g.fill(a,top+3,Math.max(a+1,bb-1),bottom-3,j%2==0?0xff8c9aa2:0xffb57951);}
   g.drawString(font,"Pb / PbO2 / electrolyte",px+5,py+1,FG,false);
   draw(g,d.series()+"S "+d.parallel()+"P / "+(d.series()*d.parallel())+" compartments",px,py+70,OK);
   draw(g,n(p.nominalV)+" V | "+n(p.ah)+" Ah",px,py+81,FG);
   draw(g,n(p.nominalWh()/1000)+" kWh nominal",px,py+92,FG);
   draw(g,n(r.electrolyteLitres())+" L / "+n(r.massKg())+" kg",px,py+103,FG);
   draw(g,"Volume "+n(r.occupiedFraction()*100)+"% / R "+n(p.r0*1000)+" mOhm",px,py+114,FG);
   g.fill(px,py+126,px+144,py+133,0xff101a20);g.fill(px,py+126,px+(int)(144*Math.min(1,r.occupiedFraction())),py+133,OK);
   int y0=py+137;draw(g,enclosure.width+" x "+enclosure.height+" x "+enclosure.depth+" m enclosure",px,y0,MUTED);
  }catch(IllegalArgumentException ex){draw(g,"INVALID DESIGN",px,py+70,BAD);String msg=ex.getMessage();if(msg!=null){int at=0;for(int j=0;j<4&&at<msg.length();j++){String line=font.plainSubstrByWidth(msg.substring(at),144);if(line.isEmpty())break;draw(g,line,px,py+82+j*11,BAD);at+=line.length();}}}
  g.fill(x+6,y+190,x+W-6,y+211,0xff162128);
  if(data.getBoolean("configured")){
   draw(g,"SOC "+n(data.getDouble("soc")*100)+"% / SOH "+n(data.getDouble("soh")*100)+"%",x+9,y+192,OK);
   draw(g,"V "+n(data.getDouble("voltage"))+" / A "+n(data.getDouble("current")),x+166,y+192,FG);
   draw(g,"Temp "+n(data.getDouble("temperature"))+" C / damage "+n(data.getDouble("damage")*100)+"%",x+9,y+202,FG);
   draw(g,"Power "+n(data.getDouble("power"))+" W",x+166,y+202,FG);
  }else draw(g,"Unassembled: open circuit, zero stored energy",x+9,y+197,MUTED);
  g.drawString(font,"Operator construction / no BMS",x+8,y+220,MUTED,false);
  super.render(g,mx,my,partial);
 }
}
