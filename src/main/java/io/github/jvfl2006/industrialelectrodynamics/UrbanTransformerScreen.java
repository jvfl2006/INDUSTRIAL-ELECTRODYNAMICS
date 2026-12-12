package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
final class UrbanTransformerScreen extends Screen{
 private final BlockPos pos;private CompoundTag data;private int x,y,ticks,age;private Button reset,apply,connectionButton,tapButton,overloadButton;private EditBox primary,secondary,kva;private boolean settingsPage,overload;private String connection;private int tap;
 private static Component tr(String k){return Component.translatable("ied.urban.tx."+k);}
 private UrbanTransformerScreen(BlockPos p,CompoundTag d){super(Component.translatable("block.industrialelectrodynamics."+d.getString("rating")));pos=p;data=d;}
 static void receive(LabNetwork.Panel p){var mc=Minecraft.getInstance();if(p.open())mc.setScreen(new UrbanTransformerScreen(p.pos(),p.data()));else if(mc.screen instanceof UrbanTransformerScreen s&&s.pos.equals(p.pos())){s.data=p.data();s.age=0;s.refresh();}}
 private void refresh(){boolean edit=data.getBoolean("editable")&&age<100;if(reset!=null)reset.active=edit&&data.getBoolean("tripped")&&data.getDouble("oilC")<=80;if(apply!=null){boolean allowed=edit&&!data.getBoolean("wired")&&data.getDouble("energy")<=1e-4;apply.active=allowed;primary.setEditable(allowed);secondary.setEditable(allowed);kva.setEditable(allowed);connectionButton.active=allowed&&data.getInt("phases")==3;tapButton.active=overloadButton.active=allowed;}}
 private EditBox field(int dx,int dy,double value){var e=new EditBox(font,x+dx,y+dy,134,18,Component.empty());e.setMaxLength(12);e.setValue(Double.toString(value));return addRenderableWidget(e);}
 private void send(){try{double p=Double.parseDouble(primary.getValue()),s=Double.parseDouble(secondary.getValue()),k=Double.parseDouble(kva.getValue());if(!Double.isFinite(p)||!Double.isFinite(s)||!Double.isFinite(k)||k*1000!=(int)(k*1000))return;var t=new CompoundTag();t.putBoolean("configure",true);t.putDouble("primaryV",p);t.putDouble("secondaryV",s);t.putInt("ratedVA",(int)(k*1000));t.putString("connection",connection);t.putInt("tap",tap);t.putBoolean("overload",overload);LabNetwork.request(pos,true,t);}catch(NumberFormatException ignored){}}
 @Override protected void init(){x=(width-310)/2;y=(height-240)/2;clearWidgets();reset=apply=null;
  addRenderableWidget(Button.builder(tr(settingsPage?"monitor":"settings"),b->{settingsPage=!settingsPage;init();}).bounds(x+120,y+214,105,18).build());
  addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+230,y+214,68,18).build());
  if(settingsPage){
   primary=field(12,49,data.getDouble("primaryV"));secondary=field(164,49,data.getDouble("secondaryV"));kva=field(12,91,data.getInt("ratedVA")/1000.0);
   connection=data.getString("connection");tap=data.getInt("tap");overload=data.getBoolean("overload");
   connectionButton=addRenderableWidget(Button.builder(Component.literal(connection),b->{var choices=java.util.List.of("Yy","Dy","Yd","Dd");connection=choices.get((choices.indexOf(connection)+1)%choices.size());b.setMessage(Component.literal(connection));}).bounds(x+164,y+91,134,18).build());
   tapButton=addRenderableWidget(Button.builder(Component.literal(tap*2.5+"%"),b->{tap=tap==2?-2:tap+1;b.setMessage(Component.literal(tap*2.5+"%"));}).bounds(x+12,y+133,134,18).build());
   overloadButton=addRenderableWidget(Button.builder(tr(overload?"enabled":"disabled"),b->{overload=!overload;b.setMessage(tr(overload?"enabled":"disabled"));}).bounds(x+164,y+133,134,18).build());
   apply=addRenderableWidget(Button.builder(tr("apply"),b->send()).bounds(x+12,y+214,100,18).build());
  }else reset=addRenderableWidget(Button.builder(Component.translatable("ied.urban.board.reset"),b->{var t=new CompoundTag();t.putBoolean("reset",true);LabNetwork.request(pos,true,t);}).bounds(x+12,y+214,100,18).build());
  refresh();
 }
 @Override public boolean isPauseScreen(){return false;}
 @Override public void tick(){age++;refresh();if(++ticks%20==0)LabNetwork.request(pos,false,new CompoundTag());}
 private void line(GuiGraphics g,String text,int dx,int dy,int color){g.drawString(font,text,x+dx,y+dy,color,false);}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
  renderBackground(g);g.fill(x-1,y-1,x+311,y+241,0xff75858a);g.fill(x,y,x+310,y+240,0xff253238);g.fill(x,y,x+310,y+26,0xff3c5159);
  line(g,title.getString(),10,9,0xffe7ecef);
  if(settingsPage){
   line(g,tr("primary").getString(),12,35,0xffdfb683);line(g,tr("secondary").getString(),164,35,0xff88cee6);
   line(g,tr("capacity").getString(),12,77,0xffd6e2e5);line(g,tr("connection").getString(),164,77,0xffd6e2e5);
   line(g,"TAP (+/- 5%)",12,119,0xffd6e2e5);line(g,tr("overload").getString(),164,119,0xffd6e2e5);
   line(g,tr(data.getBoolean("wired")?"disconnect":"range").getString(),12,163,0xffe0c58c);
   line(g,tr("range2").getString(),12,176,0xffd6e2e5);line(g,tr("hardProtection").getString(),12,189,0xff9bd9b9);
   super.render(g,mx,my,pt);return;
  }
  boolean valid=age<100&&!data.getBoolean("numericalSuspended")&&data.getBoolean("measured");
  line(g,EngineeringDisplay.quantity(data.getDouble("primaryV"),"V")+" / "+EngineeringDisplay.quantity(data.getDouble("secondaryV"),"V")+" | "+data.getInt("ratedVA")/1000+" kVA "+data.getString("connection"),10,35,0xffe0c58c);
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
