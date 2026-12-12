package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
final class UrbanBoardScreen extends Screen{
 private final BlockPos pos;private CompoundTag data;private int x,y,selected,ticks,age;private Button toggle,reset,link,unlink;
 private UrbanBoardScreen(BlockPos p,CompoundTag d){super(tr("title"));pos=p;data=d;}
 static Component tr(String k){return Component.translatable("ied.urban.board."+k);}
 static void receive(LabNetwork.Panel p){var mc=Minecraft.getInstance();if(p.open())mc.setScreen(new UrbanBoardScreen(p.pos(),p.data()));else if(mc.screen instanceof UrbanBoardScreen s&&s.pos.equals(p.pos())){s.data=p.data();s.age=0;s.refresh();}}
 private CompoundTag circuit(){return data.getCompound("c"+selected);}
 private void refresh(){if(toggle==null)return;boolean edit=data.getBoolean("editable")&&age<100;toggle.setMessage(tr(circuit().getBoolean("enabled")?"off":"on"));toggle.active=edit&&!circuit().getBoolean("tripped");reset.active=edit&&circuit().getBoolean("tripped");link.active=unlink.active=edit;}
 private void command(boolean enabled,boolean reset){var t=new CompoundTag();t.putInt("circuit",selected);t.putBoolean("enabled",enabled);t.putBoolean("reset",reset);t.putDouble("limit",circuit().getDouble("limit"));LabNetwork.request(pos,true,t);}
 private void links(int a){var t=new CompoundTag();t.putInt("circuit",selected);t.putInt("linkAction",a);LabNetwork.request(pos,true,t);}
 @Override protected void init(){x=(width-330)/2;y=(height-238)/2;clearWidgets();for(int i=0;i<4;i++){int n=i;addRenderableWidget(Button.builder(Component.literal("C"+(i+1)),b->{selected=n;init();}).bounds(x+12+i*77,y+33,72,20).build()).active=i!=selected;}
  toggle=addRenderableWidget(Button.builder(tr("on"),b->command(!circuit().getBoolean("enabled"),false)).bounds(x+12,y+166,145,20).build());
  reset=addRenderableWidget(Button.builder(tr("reset"),b->command(false,true)).bounds(x+165,y+166,151,20).build());
  link=addRenderableWidget(Button.builder(tr("link"),b->links(1)).bounds(x+12,y+190,145,20).build());
  unlink=addRenderableWidget(Button.builder(tr("unlink"),b->links(0)).bounds(x+165,y+190,151,20).build());
  addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+250,y+215,66,18).build());refresh();
 }
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){age++;if(++ticks%20==0)LabNetwork.request(pos,false,new CompoundTag());}
 private void line(GuiGraphics g,String s,int dy,int color){g.drawString(font,s,x+16,y+dy,color,false);}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){renderBackground(g);g.fill(x-1,y-1,x+331,y+239,0xff77878d);g.fill(x,y,x+330,y+238,0xff29363c);g.fill(x,y,x+330,y+26,0xff465b65);
  line(g,title.getString(),9,0xffe1e8eb);var c=circuit();var linked=data.getIntArray("linked");boolean live=age<100&&!data.getBoolean("numericalSuspended")&&c.getBoolean("measured");
  g.fill(x+12,y+62,x+318,y+153,0xff14252b);
  line(g,"C"+(selected+1)+"   "+tr(c.getBoolean("tripped")?"tripped":c.getBoolean("enabled")?"closed":"open").getString(),69,c.getBoolean("tripped")?0xffee8c75:0xff9bd9b9);
  line(g,"V RMS "+(live?EngineeringDisplay.quantity(c.getDouble("vrms"),"V"):"--")+"    I RMS "+(live?EngineeringDisplay.quantity(c.getDouble("irms"),"A"):"--"),86,0xffdce8ef);
  line(g,"P "+(live?EngineeringDisplay.quantity(c.getDouble("watts"),"W"):"--")+"    "+c.getDouble("limit")+" A",103,0xffdce8ef);
  line(g,"E "+EngineeringDisplay.quantity(c.getDouble("joules"),"J")+"    "+tr("linked").getString()+": "+(linked.length==4?linked[selected]:0),120,0xffdce8ef);
  line(g,tr("radius").getString(),137,0xff9baeb8);
  super.render(g,mx,my,pt);
 }
}
