package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
final class UrbanEnergyScreen extends Screen{
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks,age;private Button toggle,mode,reset;
 private UrbanEnergyScreen(BlockPos p,CompoundTag d){super(tr("title"));pos=p;data=d;}
 static Component tr(String k){return Component.translatable("ied.urban.fe."+k);}
 static void receive(LabNetwork.Panel p){var mc=Minecraft.getInstance();if(p.open())mc.setScreen(new UrbanEnergyScreen(p.pos(),p.data()));else if(mc.screen instanceof UrbanEnergyScreen s&&s.pos.equals(p.pos())){s.data=p.data();s.age=0;s.refresh();}}
 private void send(boolean enabled,boolean imp,boolean reset){var t=new CompoundTag();t.putBoolean("enabled",enabled);t.putBoolean("import",imp);t.putBoolean("reset",reset);LabNetwork.request(pos,true,t);}
 private void refresh(){if(toggle==null)return;boolean edit=data.getBoolean("editable")&&age<100;toggle.setMessage(tr(data.getBoolean("enabled")?"off":"on"));mode.setMessage(tr(data.getBoolean("import")?"import":"export"));toggle.active=edit&&!data.getBoolean("fault");mode.active=edit&&data.getDouble("stored")<1&&!data.getBoolean("enabled");reset.active=edit&&data.getBoolean("fault");}
 @Override protected void init(){x=(width-310)/2;y=(height-220)/2;clearWidgets();
  toggle=addRenderableWidget(Button.builder(tr("on"),b->send(!data.getBoolean("enabled"),data.getBoolean("import"),false)).bounds(x+10,y+166,90,20).build());
  mode=addRenderableWidget(Button.builder(tr("export"),b->send(false,!data.getBoolean("import"),false)).bounds(x+105,y+166,106,20).build());
  reset=addRenderableWidget(Button.builder(tr("reset"),b->send(false,data.getBoolean("import"),true)).bounds(x+216,y+166,84,20).build());
  addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+230,y+194,70,18).build());refresh();}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){age++;if(++ticks%20==0)LabNetwork.request(pos,false,new CompoundTag());}
 private void line(GuiGraphics g,String text,int dy,int c){g.drawString(font,text,x+14,y+dy,c,false);}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){renderBackground(g);g.fill(x-1,y-1,x+311,y+221,0xff7f919a);g.fill(x,y,x+310,y+220,0xff29373d);g.fill(x,y,x+310,y+26,0xff405864);line(g,title.getString(),9,0xffe6edf0);
  boolean valid=age<100&&!data.getBoolean("numericalSuspended")&&data.getBoolean("measured");double stored=data.getDouble("stored");line(g,tr(data.getBoolean("fault")?"fault":data.getBoolean("enabled")?"active":"inactive").getString()+" | "+tr(data.getBoolean("import")?"import":"export").getString(),36,data.getBoolean("fault")?0xfff38f77:0xff90d9b4);
  line(g,EngineeringDisplay.quantity(stored,"J")+" / 100 kJ",53,0xffd5e2ea);g.fill(x+14,y+67,x+296,y+76,0xff17272e);g.fill(x+14,y+67,x+14+(int)(282*Math.min(1,Math.max(0,stored/100000))),y+76,0xff7bbca5);
  line(g,"V "+(valid?EngineeringDisplay.quantity(data.getDouble("vrms"),"V"):"--")+"  I "+(valid?EngineeringDisplay.quantity(data.getDouble("irms"),"A"):"--"),86,0xffdce8ed);
  line(g,"P "+(valid?EngineeringDisplay.quantity(data.getDouble("watts"),"W"):"--")+" | 95% | 1 FE/J",101,0xffdce8ed);
  line(g,"In "+EngineeringDisplay.quantity(data.getDouble("input"),"J")+"  Out "+EngineeringDisplay.quantity(data.getDouble("output"),"J"),116,0xffdce8ed);
  line(g,tr("loss").getString()+": "+EngineeringDisplay.quantity(data.getDouble("loss"),"J"),131,0xffc8bba0);line(g,"10,000 FE/t | 220 V DC",146,0xffa7bdc7);super.render(g,mx,my,pt);}
}
