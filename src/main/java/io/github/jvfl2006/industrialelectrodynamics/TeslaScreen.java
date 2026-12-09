package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;
/** Functional diagnostic panel; final visual treatment is deliberately deferred. */
final class TeslaScreen extends Screen {
 private int W,H;private boolean diagnostics;
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks;private EditBox p,s,trim,power;private Button apply,toggle,reset;
 TeslaScreen(BlockPos p,CompoundTag d){super(Component.translatable("block.industrialelectrodynamics.tesla_controller"));pos=p;data=d;}
 static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new TeslaScreen(m.pos(),m.data()));else if(mc.screen instanceof TeslaScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.refresh();}}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
 private int col(int i){return 8+i*(W-16)/4;}
 private EditBox edit(int a,double v){var e=new EditBox(font,x+a,y+H-53,(W-16)/4-4,18,Component.empty());e.setValue(Double.toString(v));e.setMaxLength(10);return addRenderableWidget(e);}
 @Override protected void init(){
  W=Math.min(350,width-8);H=Math.min(224,height-8);x=(width-W)/2;y=(height-H)/2;
  p=edit(col(0),data.getInt("p"));s=edit(col(1),data.getInt("s"));trim=edit(col(2),data.getDouble("trim"));power=edit(col(3),data.getDouble("power")*100);
  int bw=(W-16)/4-4,by=y+H-27;
  apply=addRenderableWidget(Button.builder(Component.literal("Apply"),b->send(false,true)).bounds(x+col(0),by,bw,20).build());
  toggle=addRenderableWidget(Button.builder(Component.literal("Enable"),b->send(!data.getBoolean("enabled"),false)).bounds(x+col(1),by,bw,20).build());
  reset=addRenderableWidget(Button.builder(Component.literal("Reset"),b->{var n=new CompoundTag();n.putBoolean("reset",true);LabNetwork.request(pos,true,n);}).bounds(x+col(2),by,bw,20).build());
  addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+col(3),by,bw,20).build());
  addRenderableWidget(Button.builder(Component.literal("Diagnostics"),b->{diagnostics=!diagnostics;b.setMessage(Component.literal(diagnostics?"Overview":"Diagnostics"));}).bounds(x+W-96,y+4,90,18).build());refresh();
 }
 private void refresh(){if(apply==null)return;boolean edit=data.getBoolean("editable"),running=data.getBoolean("enabled"),cool=data.getDouble("stored")<=.001,fault=!"NONE".equals(data.getString("fault"));boolean can=edit&&!running&&cool;
  p.setEditable(can);s.setEditable(can);trim.setEditable(can);power.setEditable(can);apply.active=can;toggle.active=edit&&(running||data.getBoolean("formed")&&!fault);toggle.setMessage(Component.literal(running?"Disable":"Enable"));reset.active=edit&&fault;
 }
 private double v(EditBox e){return Double.parseDouble(e.getValue().replace(',','.'));}
 private void send(boolean enable,boolean settings){try{var n=new CompoundTag();n.putDouble("p",settings?v(p):data.getInt("p"));n.putDouble("s",settings?v(s):data.getInt("s"));n.putDouble("trim",settings?v(trim):data.getDouble("trim"));n.putDouble("power",settings?v(power)/100:data.getDouble("power"));n.putBoolean("enabled",enable);LabNetwork.request(pos,true,n);}catch(NumberFormatException e){if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.displayClientMessage(Component.literal("Invalid numeric setting"),false);}}
 private void t(GuiGraphics g,String s,int a,int b,int c){
  int available=Math.max(1,W-a-8);float scale=Math.min(1,available/(float)Math.max(1,font.width(s)));
  g.pose().pushPose();g.pose().translate(x+a,y+b,0);g.pose().scale(scale,scale,1);g.drawString(font,s,0,0,c,false);g.pose().popPose();
 }
 private String pct(String k){return String.format(Locale.ROOT,"%.1f%%",100*data.getDouble(k));}
 private String f(String key){return String.format(Locale.ROOT,"%.2f",data.getDouble(key));}
 @Override public void render(GuiGraphics g,int mx,int my,float partial){
  renderBackground(g);g.fill(x,y,x+W,y+H,0xff293438);g.fill(x+2,y+2,x+W-2,y+24,0xff465459);
  int green=0xffa1dfb3,muted=0xffb3c0ba,red=0xffee846e;
  t(g,font.plainSubstrByWidth(title.getString(),Math.max(1,W-108)),8,9,0xfff0e9d9);
  int top=30,step=Math.max(8,Math.min(13,(H-105)/9));
  t(g,data.getString("diagnosis")+" | "+(data.getBoolean("enabled")?"ON":"OFF")+" | "+data.getString("fault"),8,top,data.getBoolean("formed")?green:red);
  if(!diagnostics){
   t(g,"Rating "+f("rating")+" W | Input "+f("inputAvg")+" W",8,top+step,green);
   t(g,"Reserve "+f("stored")+" / "+f("capacity")+" J",8,top+2*step,green);
   t(g,"Heat "+String.format(Locale.ROOT,"%.1f%%",100*data.getDouble("heat")/Math.max(1,data.getDouble("heatLimit")))+" | "+f("heat")+" J",8,top+3*step,muted);
   t(g,"RF "+pct("amplitude")+" | "+data.getString("arcMode")+" | Reach "+f("reach")+" b",8,top+4*step,muted);
   t(g,"Target "+f("distance")+" b | "+data.getString("targetReturn"),8,top+5*step,muted);
   t(g,"Field "+f("field")+" | Ion "+pct("ion")+" | "+data.getString("channelMode"),8,top+6*step,muted);
   t(g,"Ring "+(data.getInt("radius")*2+1)+" | Sections "+data.getInt("sections")+" | Ratio "+f("ratio")+" | Tune "+f("tuning"),8,top+7*step,muted);
   int barY=top+8*step;g.fill(x+8,y+barY,x+W-8,y+barY+5,0xff101e23);g.fill(x+8,y+barY,x+8+(int)((W-16)*Math.max(0,Math.min(1,data.getDouble("amplitude")))),y+barY+5,green);
  }else{
   t(g,"Input "+f("inputAvg")+" W | Command "+f("commandW")+" W",8,top+step,green);
   t(g,"RF allocated "+f("arcAvg")+" W | Emitted "+f("emittedW")+" W",8,top+2*step,muted);
   t(g,"Loss total "+f("lossAvg")+" W",8,top+3*step,muted);
   t(g,"Internal "+f("internalAvg")+" W | External "+f("externalAvg")+" W",8,top+4*step,muted);
   t(g,"Reserve change "+f("reserveAvg")+" W",8,top+5*step,muted);
   t(g,"Residual "+f("residual")+" W | 1 s window",8,top+6*step,muted);
   t(g,"Discharge "+f("discharge")+" J/tick | "+data.getString("channelMode"),8,top+7*step,muted);
   t(g,"Heat "+f("heat")+" / "+f("heatLimit")+" J",8,top+8*step,muted);
  }
  t(g,"Primary",col(0),H-65,muted);t(g,"Secondary",col(1),H-65,muted);t(g,"Trim",col(2),H-65,muted);t(g,"Power %",col(3),H-65,muted);
  super.render(g,mx,my,partial);
 }
    void graphicalFixtureTab(int selected){if(!NativePreviewPolicy.clientSmokeEnabled())throw new IllegalStateException("fixture only");diagnostics=selected==1;rebuildWidgets();}
}
