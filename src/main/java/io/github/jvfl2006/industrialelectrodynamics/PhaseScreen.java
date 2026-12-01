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
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks;private Button apply;private final Map<String,EditBox> fields=new LinkedHashMap<>();
 private static final int W=330,H=256;
 private PhaseScreen(BlockPos p,CompoundTag d){super(Component.translatable("block.industrialelectrodynamics."+d.getString("device")));pos=p;data=d;}
 static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new PhaseScreen(m.pos(),m.data()));else if(mc.screen instanceof PhaseScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.refresh();}}
 private boolean line(){return data.getString("device").equals("three_phase_line");}
 private boolean source(){return data.getString("device").equals("three_phase_test_source");}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
 @Override protected void init(){
  x=(width-W)/2;y=(height-H)/2;clearWidgets();fields.clear();String[] keys=line()?new String[]{"length","rp","lp","cp"}:source()?new String[]{"volts","hz","resistance","trip"}:new String[]{"trip"};
  for(int i=0;i<keys.length;i++){String k=keys[i];var e=new EditBox(font,x+11+(i%2)*156,y+175+(i/2)*29,146,17,Component.literal(k));e.setMaxLength(20);e.setValue(Double.toString(data.getDouble(k)));fields.put(k,e);addRenderableWidget(e);}
  apply=addRenderableWidget(Button.builder(Component.literal(line()?"Apply line": "Apply / toggle"),b->send(!data.getBoolean("enabled"),false)).bounds(x+11,y+229,122,19).build());
  if(!line())addRenderableWidget(Button.builder(Component.literal("Reset trip"),b->send(false,true)).bounds(x+140,y+229,92,19).build());
  addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+239,y+229,80,19).build());refresh();
 }
 private void refresh(){boolean ok=data.getBoolean("editable")&&(!line()||!data.getBoolean("wired"));fields.values().forEach(e->e.setEditable(ok));if(apply!=null)apply.active=ok;}
 private void send(boolean enable,boolean reset){try{var t=data.copy();for(var e:fields.entrySet())t.putDouble(e.getKey(),Double.parseDouble(e.getValue().getValue().replace(',','.')));t.putBoolean("enabled",enable);t.putBoolean("reset",reset);LabNetwork.request(pos,true,t);}catch(NumberFormatException ignored){}}
 private void txt(GuiGraphics g,String t,int a,int b,int c){g.drawString(font,t,x+a,y+b,c,false);}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
   renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff829198);g.fill(x,y,x+W,y+H,0xff29363a);g.fill(x+2,y+2,x+W-2,y+24,0xff41515a);txt(g,title.getString(),10,8,0xffecede0);
   var phases=data.getList("phases",10);int[] color={0xffdb816b,0xffdbc071,0xff86acd9};
   for(int j=0;j<3;j++){int row=31+j*33;g.fill(x+10,y+row,x+320,y+row+30,0xff152228);txt(g,""+(char)('A'+j),17,row+10,color[j]);var r=phases.getCompound(j);txt(g,r.getBoolean("measured")?String.format(Locale.ROOT,"%.2f V  |  %.3f A  |  %.2f W",r.getDouble("vrms"),r.getDouble("irms"),r.getDouble("watts")):"No solved measurement",36,row+10,0xffb5dfc4);}
   txt(g,data.getBoolean("lineMeasured")?String.format(Locale.ROOT,"AB %.2f V | BC %.2f V | CA %.2f V",data.getDouble("vab"),data.getDouble("vbc"),data.getDouble("vca")):"Line RMS: awaiting samples",11,132,0xffb5dfc4);
   txt(g,line()?(data.getBoolean("wired")?"Disconnect to configure pi section":"R-L series / C shunts to neutral"):data.getBoolean("tripped")?"TRIPPED":data.getBoolean("live")?"LIVE":data.getBoolean("enabled")?"REQUESTED / PENDING":"OFF",11,154,data.getBoolean("tripped")?0xffff8470:0xffc1d7c8);
   int j=0;for(String k:fields.keySet()){String label=switch(k){case "volts"->"Phase V RMS";case "hz"->"Frequency Hz";case "resistance"->"Series ohm";case "trip"->"Trip A";case "length"->"Length m";case "rp"->"R ohm/m";case "lp"->"L H/m";case "cp"->"C F/m";default->k;};txt(g,label,11+(j%2)*156,164+(j/2)*29,0xffc0b8a6);j++;}
   super.render(g,mx,my,pt);
 }
}
