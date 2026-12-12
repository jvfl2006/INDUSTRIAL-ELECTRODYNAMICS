package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
final class UrbanTransformerScreen extends Screen{
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks,age;private Button reset;
 private UrbanTransformerScreen(BlockPos p,CompoundTag d){super(Component.translatable("block.industrialelectrodynamics."+d.getString("rating")));pos=p;data=d;}
 static void receive(LabNetwork.Panel p){var mc=Minecraft.getInstance();if(p.open())mc.setScreen(new UrbanTransformerScreen(p.pos(),p.data()));else if(mc.screen instanceof UrbanTransformerScreen s&&s.pos.equals(p.pos())){s.data=p.data();s.age=0;s.refresh();}}
 private void refresh(){if(reset!=null)reset.active=data.getBoolean("editable")&&data.getBoolean("tripped")&&data.getDouble("oilC")<=80;}
 @Override protected void init(){x=(width-310)/2;y=(height-240)/2;reset=addRenderableWidget(Button.builder(Component.translatable("ied.urban.board.reset"),b->{var t=new CompoundTag();t.putBoolean("reset",true);LabNetwork.request(pos,true,t);}).bounds(x+12,y+214,90,18).build());refresh();addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+230,y+214,68,18).build());}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){age++;if(++ticks%20==0)LabNetwork.request(pos,false,new CompoundTag());}
 private void line(GuiGraphics g,String text,int dx,int dy,int color){g.drawString(font,text,x+dx,y+dy,color,false);}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
  renderBackground(g);g.fill(x-1,y-1,x+311,y+241,0xff75858a);g.fill(x,y,x+310,y+240,0xff253238);g.fill(x,y,x+310,y+26,0xff3c5159);
  line(g,title.getString(),10,9,0xffe7ecef);
  boolean valid=age<100&&!data.getBoolean("numericalSuspended")&&data.getBoolean("measured");
  line(g,(data.getInt("phases")==3?"13.8 kV / 380 V (L-L) | ":"13.8 kV / 220 V | ")+data.getInt("ratedVA")/1000+" kVA",10,35,0xffe0c58c);
  int n=data.getInt("phases");
  for(int i=0;i<n;i++){var p=data.getCompound("phase"+i);int yy=56+i*31;g.fill(x+9,y+yy,x+301,y+yy+27,0xff15242a);
   line(g,String.valueOf((char)('A'+i))+"  P "+(valid&&p.getBoolean("pmeasured")?EngineeringDisplay.quantity(p.getDouble("pv"),"V")+"   "+EngineeringDisplay.quantity(p.getDouble("pi"),"A"):"--"),15,yy+3,0xffdfb683);
   line(g,"    S "+(valid&&p.getBoolean("smeasured")?EngineeringDisplay.quantity(p.getDouble("sv"),"V")+"   "+EngineeringDisplay.quantity(p.getDouble("si"),"A"):"--"),15,yy+15,0xff88cee6);}
  line(g,"P in: "+(valid?EngineeringDisplay.quantity(data.getDouble("inputW"),"W"):"--"),12,155,0xffd6e2e5);
  line(g,"P out: "+(valid?EngineeringDisplay.quantity(data.getDouble("outputW"),"W"):"--"),12,168,0xffd6e2e5);
  double load=valid?data.getDouble("outputVA")/Math.max(1,data.getInt("ratedVA")):0;
  g.fill(x+12,y+185,x+298,y+190,0xff41525a);g.fill(x+12,y+185,x+12+(int)(286*Math.min(1,Math.max(0,load))),y+190,load>1?0xffed735d:0xff86cfaa);
  line(g,Component.translatable("ied.urban.tx.oil").getString()+" "+String.format(java.util.Locale.ROOT,"%.1f C",data.getDouble("oilC"))+" | "+Component.translatable(data.getBoolean("tripped")?"ied.urban.board.tripped":"ied.urban.board.closed").getString(),12,198,data.getBoolean("tripped")?0xffee8c75:0xff9bd9b9);
  super.render(g,mx,my,pt);
 }
}
