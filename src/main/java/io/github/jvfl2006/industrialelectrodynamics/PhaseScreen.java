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
final class PhaseScreen extends Screen{
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks;private Button apply,option,trigger;private boolean diagnosticsPage,phasorPage,reverse,phaseGuard,redstoneStart;private final Map<String,EditBox> fields=new LinkedHashMap<>();
 private static final int W=330,H=232,FOOTER=207;
 private PhaseScreen(BlockPos p,CompoundTag d){super(Component.translatable("block.industrialelectrodynamics."+d.getString("device")));pos=p;data=d;reverse=d.getBoolean("reverse");phaseGuard=d.getBoolean("phaseGuard");redstoneStart=d.getBoolean("redstoneStart");}
 static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new PhaseScreen(m.pos(),m.data()));else if(mc.screen instanceof PhaseScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.refresh();}}
 private boolean line(){return data.getString("device").equals("three_phase_line");}
 private boolean source(){return data.getString("device").equals("three_phase_test_source");}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
 @Override protected void init(){
  x=(width-W)/2;y=(height-H)/2;clearWidgets();fields.clear();apply=null;option=null;trigger=null;
  if(data.getBoolean("board")){addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+239,y+FOOTER,80,19).build());return;}
  addRenderableWidget(Button.builder(Component.literal(diagnosticsPage?"Settings":"Diagnostics"),b->{diagnosticsPage=!diagnosticsPage;init();}).bounds(x+225,y+3,94,18).build());
  if(diagnosticsPage){addRenderableWidget(Button.builder(Component.literal(phasorPage?"Waveform":"Phasors"),b->{phasorPage=!phasorPage;init();}).bounds(x+11,y+FOOTER,90,19).build());addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+239,y+FOOTER,80,19).build());return;}
  if(!line()&&!data.getBoolean("tripped"))option=addRenderableWidget(Button.builder(Component.literal(source()?(reverse?"ACB":"ABC"):(phaseGuard?"Phase loss: ON":"Phase loss: OFF")),b->{if(source())reverse=!reverse;else phaseGuard=!phaseGuard;b.setMessage(Component.literal(source()?(reverse?"ACB":"ABC"):(phaseGuard?"Phase loss: ON":"Phase loss: OFF")));}).bounds(x+166,y+124,source()?44:153,17).build());
  if(source())trigger=addRenderableWidget(Button.builder(triggerLabel(),b->{redstoneStart=!redstoneStart;b.setMessage(triggerLabel());}).bounds(x+215,y+124,104,17)
      .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("ied.phase.redstone_help"))).build());
  String[] keys=line()?new String[]{"length","rp","lp","cp"}:source()?new String[]{"volts","hz","phase","resistance","trip"}:new String[]{"trip"};
  int columns=source()?3:2, spacing=312/columns;
  for(int i=0;i<keys.length;i++){String k=keys[i];var e=new EditBox(font,x+11+(i%columns)*spacing,y+157+(i/columns)*26,spacing-10,17,Component.literal(k));e.setMaxLength(20);e.setValue(Double.toString(data.getDouble(k)));fields.put(k,e);addRenderableWidget(e);}
  if(fields.containsKey("phase"))fields.get("phase").setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("ied.phase.initial_phase_hint")));
  apply=addRenderableWidget(Button.builder(Component.literal(line()?"Apply line": "Apply / toggle"),b->send(!data.getBoolean("enabled"),false)).bounds(x+11,y+FOOTER,122,19).build());
  if(!line())addRenderableWidget(Button.builder(Component.literal("Reset trip"),b->send(false,true)).bounds(x+140,y+FOOTER,92,19).build());
  addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+239,y+FOOTER,80,19).build());refresh();
 }
 private Component triggerLabel(){return Component.translatable(redstoneStart?"ied.phase.redstone_start":"ied.phase.manual_start");}
 boolean graphicalFixtureRedstone(){
  return NativePreviewPolicy.clientSmokeEnabled()&&source()&&trigger!=null&&trigger.active
   &&y>0&&y+H<height&&fields.containsKey("phase")&&data.getBoolean("redstoneStart")&&data.getDouble("phase")==30&&!data.getBoolean("live");
 }
 private void refresh(){boolean ok=data.getBoolean("editable")&&(!line()||!data.getBoolean("wired"));fields.values().forEach(e->e.setEditable(ok));if(apply!=null)apply.active=ok;if(option!=null)option.active=ok;if(trigger!=null)trigger.active=ok;}
 private void send(boolean enable,boolean reset){try{var t=data.copy();for(var e:fields.entrySet())t.putDouble(e.getKey(),Double.parseDouble(e.getValue().getValue().replace(',','.')));t.putBoolean("reverse",reverse);t.putBoolean("phaseGuard",phaseGuard);if(source())t.putBoolean("redstoneStart",redstoneStart);t.putBoolean("enabled",enable);t.putBoolean("reset",reset);LabNetwork.request(pos,true,t);}catch(NumberFormatException ignored){Minecraft.getInstance().player.displayClientMessage(Component.literal("IED: Invalid numeric field; use a decimal number or scientific notation."),false);}}
 private void txt(GuiGraphics g,String t,int a,int b,int c){g.drawString(font,t,x+a,y+b,c,false);}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
   renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff829198);g.fill(x,y,x+W,y+H,0xff29363a);g.fill(x+2,y+2,x+W-2,y+24,0xff41515a);txt(g,title.getString(),10,8,0xffecede0);
   if(data.getBoolean("board")){renderBoard(g);super.render(g,mx,my,pt);return;}
   if(diagnosticsPage){renderDiagnostics(g);super.render(g,mx,my,pt);return;}
   var phases=data.getList("phases",10);int[] color={0xffdb816b,0xffdbc071,0xff86acd9};
   for(int j=0;j<3;j++){int row=27+j*27;g.fill(x+10,y+row,x+320,y+row+24,0xff152228);txt(g,""+(char)('A'+j),17,row+8,color[j]);var r=phases.getCompound(j);txt(g,r.getBoolean("measured")?String.format(Locale.ROOT,"%.2f V  |  %.3f A  |  %.2f W",r.getDouble("vrms"),r.getDouble("irms"),r.getDouble("watts")):"No solved measurement",36,row+8,0xffb5dfc4);}
   txt(g,data.getBoolean("lineMeasured")?String.format(Locale.ROOT,"AB %.2f V | BC %.2f V | CA %.2f V",data.getDouble("vab"),data.getDouble("vbc"),data.getDouble("vca")):"Line RMS: awaiting samples",11,111,0xffb5dfc4);
   txt(g,line()?(data.getBoolean("wired")?"Disconnect to configure pi section":"R-L series / C shunts to neutral"):data.getBoolean("tripped")?"TRIPPED: "+(data.getString("tripCause").isEmpty()?"UNKNOWN":data.getString("tripCause")):data.getBoolean("live")?"LIVE":data.getBoolean("enabled")?"REQUESTED / PENDING":"OFF",11,125,data.getBoolean("tripped")?0xffff8470:0xffc1d7c8);
   if(data.getBoolean("tripped")&&!data.getString("tripCause").isEmpty()&&!data.getString("tripCause").contains("INVALID"))txt(g,String.format(Locale.ROOT,"Trip %.3g / %.3g%s",data.getDouble("tripValue"),data.getDouble("tripLimit"),data.getString("tripCause").equals("PHASE LOSS")?" windows":" A peak"),11,136,0xffff8470);
   int columns=source()?3:2,spacing=312/columns;
   int j=0;for(String k:fields.keySet()){String label=switch(k){case "volts"->"Phase V RMS";case "hz"->"Frequency Hz";case "phase"->Component.translatable("ied.phase.initial_phase").getString();case "resistance"->"Series ohm";case "trip"->"Trip A";case "length"->"Length m";case "rp"->"R ohm/m";case "lp"->"L H/m";case "cp"->"C F/m";default->k;};txt(g,label,11+(j%columns)*spacing,146+(j/columns)*26,0xffc0b8a6);j++;}
   super.render(g,mx,my,pt);
 }
 private void renderBoard(GuiGraphics g){
   boolean delta=data.getString("device").equals("three_phase_delta_board");
   txt(g,delta?"DELTA / 3-wire":"STAR / 3 or 4-wire",11,34,0xffb5dfc4);
   txt(g,"External windings: U1-U2, V1-V2, W1-W2",11,50,0xffc0b8a6);
   g.fill(x+10,y+65,x+320,y+165,0xff101e23);
   String[] starts={"A / U1","B / V1","C / W1"},ends={"U2","V2","W2"};
   int[] col={0xffdb816b,0xffdbc071,0xff86acd9};
   for(int j=0;j<3;j++){int xx=52+90*j;txt(g,starts[j],xx-17,72,col[j]);g.fill(x+xx,y+87,x+xx+2,y+99,col[j]);g.fill(x+xx-8,y+99,x+xx+10,y+122,0xff9ca6a2);g.fill(x+xx-5,y+102,x+xx+7,y+119,0xff101e23);g.fill(x+xx,y+122,x+xx+2,y+138,col[j]);txt(g,ends[j],xx-6,141,col[j]);}
   txt(g,delta?"Internal links: U2-B, V2-C, W2-A":"Internal links: U2-N, V2-N, W2-N",11,173,0xffb5dfc4);
   txt(g,delta?"No neutral terminal.":"N may be connected or left floating.",11,185,0xffc0b8a6);
   txt(g,"Fixed wiring board; no live changeover.",11,197,0xffc0b8a6);
 }
 private void renderPhasors(GuiGraphics g){
   g.fill(x+10,y+92,x+320,y+189,0xff101e23);
   if(!data.getBoolean("phasors")){txt(g,"Fundamental phasor unavailable",20,108,0xffc0b8a6);return;}
   int cx=96,cy=141;
   g.fill(x+cx-44,y+cy,x+cx+45,y+cy+1,0xff40504f);g.fill(x+cx,y+cy-44,x+cx+1,y+cy+45,0xff40504f);
   double[] magnitude={data.getDouble("phasorA"),data.getDouble("phasorB"),data.getDouble("phasorC")};
   double[] angle={0,data.getDouble("angleB"),data.getDouble("angleC")};int[] col={0xffdb816b,0xffdbc071,0xff86acd9};
   double max=Math.max(.01,Math.max(magnitude[0],Math.max(magnitude[1],magnitude[2])));
   for(int j=0;j<3;j++){
      double theta=Math.toRadians(angle[j]);int dx=(int)Math.round(42*magnitude[j]/max*Math.cos(theta)),dy=(int)Math.round(-42*magnitude[j]/max*Math.sin(theta));
      int steps=Math.max(1,Math.max(Math.abs(dx),Math.abs(dy)));
      for(int m=0;m<=steps;m++){int px=cx+dx*m/steps,py=cy+dy*m/steps;g.fill(x+px,y+py,x+px+2,y+py+2,col[j]);}
      txt(g,String.format(Locale.ROOT,"%c  %.2f V  %.1f deg",'A'+j,magnitude[j],angle[j]),164,107+j*23,col[j]);
   }
   txt(g,String.format(Locale.ROOT,"Fundamental estimate %.2f Hz",data.getDouble("phasorHz")),11,194,0xffc0b8a6);
 }
 private void renderDiagnostics(GuiGraphics g){
   if(!data.getBoolean("lineMeasured")){txt(g,"Awaiting synchronized solver samples",11,35,0xffc0b8a6);return;}
   txt(g,String.format(Locale.ROOT,"AB %.2f  BC %.2f  CA %.2f V",data.getDouble("vab"),data.getDouble("vbc"),data.getDouble("vca")),11,34,0xffb5dfc4);
   txt(g,String.format(Locale.ROOT,"Total %.2f W | %.2f VA (sum) | PF %.3f",data.getDouble("totalW"),data.getDouble("totalVA"),data.getDouble("totalPF")),11,48,0xffb5dfc4);
   txt(g,String.format(Locale.ROOT,"Neutral %.3f A | Line unbalance %.2f%%",data.getDouble("neutral"),data.getDouble("unbalance")),11,62,0xffb5dfc4);
   txt(g,"Sequence: "+data.getString("sequence")+(data.getBoolean("phaseLoss")?" | PHASE LOSS":""),11,76,data.getBoolean("phaseLoss")?0xffff8470:0xffb5dfc4);
   if(phasorPage){renderPhasors(g);return;}
   g.fill(x+10,y+92,x+320,y+189,0xff101e23);
   for(int j=1;j<6;j++)g.fill(x+10+j*51,y+92,x+11+j*51,y+189,0xff243c3b);
   for(int j=1;j<4;j++)g.fill(x+10,y+92+j*24,x+320,y+93+j*24,0xff243c3b);
   int[][] q={data.getIntArray("trace0"),data.getIntArray("trace1"),data.getIntArray("trace2")};
   int[] colors={0xffdb816b,0xffdbc071,0xff86acd9};
   double peak=.01;for(var a:q)for(int z:a)peak=Math.max(peak,Math.abs(Float.intBitsToFloat(z)));
   for(int j=0;j<3;j++)for(int k=1;k<q[j].length;k++){
      int xx=11+(k-1)*307/(q[j].length-1),zz=11+k*307/(q[j].length-1);
      int yy=141-(int)(44*Float.intBitsToFloat(q[j][k-1])/peak),ww=141-(int)(44*Float.intBitsToFloat(q[j][k])/peak);
      int steps=Math.max(1,Math.max(Math.abs(zz-xx),Math.abs(ww-yy)));
      for(int m=0;m<=steps;m++){int px=xx+(zz-xx)*m/steps,py=yy+(ww-yy)*m/steps;g.fill(x+px,y+py,x+px+1,y+py+1,colors[j]);}
   }
   txt(g,String.format(Locale.ROOT,"Synchronized voltage traces | +/- %.2f V",peak),11,194,0xffc0b8a6);
 }
}
