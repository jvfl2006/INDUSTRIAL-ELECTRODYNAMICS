package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;

final class SupervisorScreen extends Screen{
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks,page;private EditBox p,s;private Button apply,choose;
 private static final int W=334,H=260;
 private SupervisorScreen(BlockPos p,CompoundTag d){super(Component.literal("IED | Magnetic circuit supervisor"));pos=p;data=d;}
 static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new SupervisorScreen(m.pos(),m.data()));else if(mc.screen instanceof SupervisorScreen sc&&sc.pos.equals(m.pos())){sc.data=m.data();sc.refresh();}}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){super.tick();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
 @Override protected void init(){
  x=(width-W)/2;y=(height-H)/2;clearWidgets();
  p=new EditBox(font,x+12,y+193,56,18,Component.literal("P turns"));p.setValue(""+data.getInt("p"));addRenderableWidget(p);
  s=new EditBox(font,x+80,y+193,56,18,Component.literal("S turns"));s.setValue(""+data.getInt("s"));addRenderableWidget(s);
  apply=addRenderableWidget(Button.builder(Component.translatable("ied.tx.apply"),b->apply()).bounds(x+148,y+193,104,18).build());
  addRenderableWidget(Button.builder(Component.literal("<"),b->page=Math.max(0,page-1)).bounds(x+258,y+151,28,18).build());
  addRenderableWidget(Button.builder(Component.literal(">"),b->page=Math.min(3,page+1)).bounds(x+290,y+151,28,18).build());
  choose=addRenderableWidget(Button.builder(Component.literal("Select core / Auto"),b->select()).bounds(x+12,y+216,140,18).build());
  addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+258,y+193,64,18).build());refresh();
 }
 private void refresh(){if(apply==null)return;boolean ok=data.getBoolean("editable")&&!data.getBoolean("wired");p.setEditable(ok);s.setEditable(ok);apply.active=ok;choose.active=ok&&!data.getList("choices",10).isEmpty();}
 private void select(){
   var choices=data.getList("choices",10);if(choices.isEmpty())return;int index=-1;
   if(data.contains("selected"))for(int i=0;i<choices.size();i++)if(choices.getCompound(i).getLong("root")==data.getLong("selected"))index=i;
   var n=new CompoundTag();n.putBoolean("select",true);if(index+1>=choices.size())n.putBoolean("auto",true);else n.putLong("root",choices.getCompound(index+1).getLong("root"));LabNetwork.request(pos,true,n);
 }
 private void apply(){try{var n=new CompoundTag();n.putDouble("p",Double.parseDouble(p.getValue()));n.putDouble("s",Double.parseDouble(s.getValue()));LabNetwork.request(pos,true,n);}catch(NumberFormatException ignored){}}
 private void txt(GuiGraphics g,String s,int xx,int yy,int c){g.drawString(font,s,x+xx,y+yy,c,false);}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
  renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff7c8c8e);g.fill(x,y,x+W,y+H,0xff29363a);g.fill(x+2,y+2,x+W-2,y+24,0xff405259);
  txt(g,title.getString(),10,8,0xffe4e4d8);
  boolean ok=data.getBoolean("formed");int yy=30;for(var l:font.split(Component.literal(data.getString("diagnosis")),310)){g.drawString(font,l,x+10,y+yy,ok?0xff9ad7ae:0xffe3ac66,false);yy+=10;}
  g.fill(x+10,y+57,x+324,y+147,0xff142025);txt(g,"COIL / DOT     N        V RMS        A RMS",16,62,0xffb7c6c9);
  var list=data.getList("coils",10);int start=Math.min(page*4,Math.max(0,((list.size()-1)/4)*4));for(int i=start;i<Math.min(start+4,list.size());i++){var c=list.getCompound(i);int row=76+(i-start)*17;int color=c.getBoolean("secondary")?0xffd0aa63:0xffd08a53;
    txt(g,"#"+(i+1)+" "+(c.getInt("sign")>0?"+":"-")+" "+c.getInt("turns")+" / "+c.getInt("sections")+"b",16,row,color);
    txt(g,c.getBoolean("measured")?String.format(Locale.ROOT,"%9.2f       %8.3f",c.getDouble("vrms"),c.getDouble("irms")):"--              --",133,row,0xff9ad7ae);
  }
  txt(g,"Phi "+String.format(Locale.ROOT,"%.5f Wb",data.getDouble("flux"))+" | "+String.format(Locale.ROOT,"%.2f J",data.getDouble("energy")),12,154,0xffdce6e3);
  if(data.getBoolean("saturated"))txt(g,"SATURATION",12,167,0xffff8364);
  txt(g,"P turns",12,181,0xffc2b1a0);txt(g,"S turns",80,181,0xffc2b1a0);
  txt(g,"Nearby: "+data.getList("choices",10).size()+" | "+(data.contains("selected")?"Pinned":"Auto"),160,221,0xffb7c6c9);
  txt(g,"Disconnect wires before changing winding geometry.",12,243,0xffb7c6c9);
  super.render(g,mx,my,pt);
 }
}
