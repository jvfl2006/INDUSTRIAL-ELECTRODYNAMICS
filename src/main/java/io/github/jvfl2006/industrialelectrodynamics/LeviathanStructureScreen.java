package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
/** Construction UI only. Operational readouts remain unavailable until the real machine is connected. */
final class LeviathanStructureScreen extends Screen{
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks,age;
 private Button form,release;
 private LeviathanStructureScreen(BlockPos pos,CompoundTag data){super(Component.literal("LVT-1700 | LEVIATHAN"));this.pos=pos;this.data=data;}
 static void receive(LabNetwork.Panel packet){
  var mc=Minecraft.getInstance();
  if(packet.open())mc.setScreen(new LeviathanStructureScreen(packet.pos(),packet.data()));
  else if(mc.screen instanceof LeviathanStructureScreen s&&s.pos.equals(packet.pos())&&s.data.getUUID("token").equals(packet.data().getUUID("token"))){s.data=packet.data();s.age=0;s.refresh();}
 }
 private static Component tr(String key){return Component.translatable("ied.leviathan.ui."+key);}
 private void refresh(){
  if(form==null)return;boolean editable=age<100&&data.getBoolean("editable");
  form.active=editable&&data.getBoolean("complete")&&!data.getBoolean("formed");release.active=editable&&data.getBoolean("formed");
 }
 @Override protected void init(){
  x=(width-280)/2;y=(height-180)/2;
  form=addRenderableWidget(Button.builder(tr("form"),b->send("form")).bounds(x+10,y+145,120,20).build());
  release=addRenderableWidget(Button.builder(tr("release"),b->send("release")).bounds(x+150,y+145,120,20).build());refresh();
 }
 private void send(String action){var n=new CompoundTag();n.putUUID("token",data.getUUID("token"));n.putString("action",action);LabNetwork.request(pos,true,n);}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());age++;refresh();}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
  renderBackground(g);g.fill(x,y,x+280,y+180,0xff152430);g.fill(x,y,x+280,y+25,0xff344c60);
  g.drawString(font,title,x+10,y+8,0xffdcecf7,false);
  int color=data.getBoolean("formed")?0xff72d6ae:0xffe9bf78;
  g.drawString(font,age>=100?tr("stale"):tr(data.getBoolean("formed")?"formed":"unformed"),x+10,y+35,color,false);
  int present=data.getInt("present"),missing=data.getInt("missing"),wrong=data.getInt("wrong"),unloaded=data.getInt("unloaded");
  int total=Math.max(1,present+missing+wrong+unloaded);g.fill(x+10,y+52,x+270,y+61,0xff47535d);g.fill(x+10,y+52,x+10+260*present/total,y+61,0xff399e80);
  String[] keys={"present","missing","wrong","unloaded"};int[] values={present,missing,wrong,unloaded};
  for(int i=0;i<4;i++)g.drawString(font,Component.translatable("ied.leviathan.ui."+keys[i],values[i]),x+10+(i%2)*140,y+70+(i/2)*15,0xffdcecf7,false);
  g.drawString(font,font.plainSubstrByWidth(tr("offline").getString(),260),x+10,y+115,0xffe9bf78,false);
  super.render(g,mx,my,pt);
 }
}
