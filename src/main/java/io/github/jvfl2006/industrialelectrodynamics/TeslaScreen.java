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
 private static final int W=350,H=324;
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks;private EditBox p,s,trim,power;private Button apply,toggle,reset;
 TeslaScreen(BlockPos p,CompoundTag d){super(Component.translatable("block.industrialelectrodynamics.tesla_controller"));pos=p;data=d;}
 static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new TeslaScreen(m.pos(),m.data()));else if(mc.screen instanceof TeslaScreen s&&s.pos.equals(m.pos())){s.data=m.data();s.refresh();}}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
 private EditBox edit(int a,double v){var e=new EditBox(font,x+a,y+256,69,18,Component.empty());e.setValue(Double.toString(v));e.setMaxLength(10);return addRenderableWidget(e);}
 @Override protected void init(){
  x=(width-W)/2;y=(height-H)/2;p=edit(12,data.getInt("p"));s=edit(87,data.getInt("s"));trim=edit(162,data.getDouble("trim"));power=edit(237,data.getDouble("power")*100);
  apply=addRenderableWidget(Button.builder(Component.literal("Apply"),b->send(false,true)).bounds(x+12,y+291,66,20).build());
  toggle=addRenderableWidget(Button.builder(Component.literal("Enable"),b->send(!data.getBoolean("enabled"),false)).bounds(x+82,y+291,80,20).build());
  reset=addRenderableWidget(Button.builder(Component.literal("Reset fault"),b->{var n=new CompoundTag();n.putBoolean("reset",true);LabNetwork.request(pos,true,n);}).bounds(x+166,y+291,80,20).build());
  addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+250,y+291,58,20).build());refresh();
 }
 private void refresh(){if(apply==null)return;boolean edit=data.getBoolean("editable"),running=data.getBoolean("enabled"),cool=data.getDouble("stored")<=.001,fault=!"NONE".equals(data.getString("fault"));boolean can=edit&&!running&&cool;
  p.setEditable(can);s.setEditable(can);trim.setEditable(can);power.setEditable(can);apply.active=can;toggle.active=edit&&(running||data.getBoolean("formed")&&!fault);toggle.setMessage(Component.literal(running?"Disable":"Enable"));reset.active=edit&&fault;
 }
 private double v(EditBox e){return Double.parseDouble(e.getValue().replace(',','.'));}
 private void send(boolean enable,boolean settings){try{var n=new CompoundTag();n.putDouble("p",settings?v(p):data.getInt("p"));n.putDouble("s",settings?v(s):data.getInt("s"));n.putDouble("trim",settings?v(trim):data.getDouble("trim"));n.putDouble("power",settings?v(power)/100:data.getDouble("power"));n.putBoolean("enabled",enable);LabNetwork.request(pos,true,n);}catch(NumberFormatException e){if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.displayClientMessage(Component.literal("Invalid numeric setting"),false);}}
 private void t(GuiGraphics g,String s,int a,int b,int c){g.drawString(font,s,x+a,y+b,c,false);}
 private String f(String key){return String.format(Locale.ROOT,"%.2f",data.getDouble(key));}
 @Override public void render(GuiGraphics g,int mx,int my,float partial){
  renderBackground(g);g.fill(x,y,x+W,y+H,0xff293438);g.fill(x+2,y+2,x+W-2,y+24,0xff465459);int green=0xffa1dfb3,muted=0xffb3c0ba,red=0xffee846e;
  t(g,title.getString(),10,8,0xfff0e9d9);t(g,data.getString("diagnosis"),12,31,data.getBoolean("formed")?green:red);
  t(g,"Fault: "+data.getString("fault")+" | "+(data.getBoolean("enabled")?"ON":"OFF"),12,44,muted);
  t(g,"Primary ring: "+(data.getInt("radius")>0?2*data.getInt("radius")+1:0)+" blocks | Secondary sections: "+data.getInt("sections"),12,58,muted);
  t(g,"Rating "+f("rating")+" W | Input avg "+(data.getBoolean("meter")?f("inputAvg"):"--")+" W",12,72,green);
  t(g,"Reserve "+f("stored")+" / "+f("capacity")+" J",12,85,green);
  t(g,"Ratio "+f("ratio")+" | Tuning "+f("tuning"),12,98,muted);
  t(g,"Heat "+String.format(Locale.ROOT,"%.1f%%",100*data.getDouble("heat")/Math.max(1,data.getDouble("heatLimit")))+" | "+f("heat")+" J",12,111,muted);
  g.fill(x+12,y+126,x+338,y+133,0xff101e23);g.fill(x+12,y+126,x+12+(int)(326*Math.max(0,Math.min(1,data.getDouble("amplitude")))),y+133,green);
  t(g,"RF amplitude "+String.format(Locale.ROOT,"%.1f%%",data.getDouble("amplitude")*100)+" | "+data.getString("arcMode")+" | Reach "+f("reach")+" b",12,139,muted);
  t(g,"Target "+f("distance")+" b | Return "+data.getString("targetReturn")+" | "+f("discharge")+" J/tick",12,152,muted);
  t(g,"RF allocated "+f("arcAvg")+" W | Total loss "+f("lossAvg")+" W",12,165,muted);
  t(g,"Emitted "+f("emittedW")+" W (20 ticks) | dE/dt "+f("reserveAvg")+" W",12,178,muted);
  t(g,"Solver energy residual "+f("residual")+" W | 1 s window",12,191,muted);
  t(g,"Field index "+f("field")+" | Ion "+String.format(Locale.ROOT,"%.0f%%",100*data.getDouble("ion"))+" | "+data.getString("channelMode"),12,204,muted);
  t(g,"Internal "+f("internalAvg")+" W | External "+f("externalAvg")+" W",12,217,muted);
  t(g,"Input command "+f("commandW")+" W",12,230,muted);
  t(g,"Primary",12,244,muted);t(g,"Secondary",87,244,muted);t(g,"Trim",162,244,muted);t(g,"Power %",237,244,muted);super.render(g,mx,my,partial);
 }
}
