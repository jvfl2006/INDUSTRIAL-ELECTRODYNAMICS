package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Locale;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidLayout;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Parametric drawing of alternating electrodes and isolated compartments, with live server telemetry. */
final class LeadAcidScreen extends Screen {
 private static final int W=318,H=236,FG=0xffe1e9ef,MUTED=0xff9aadb8,OK=0xff75d6a7,BAD=0xffff8b78;
 private static final String[] LABELS={"series","parallel","plates","width","height","thickness","separator","electrolyte"};
 private final BlockPos pos;private final LeadAcidDesign.Case enclosure;private CompoundTag data;
 private final EditBox[] fields=new EditBox[8];private boolean reversed;private Button apply,polarity;
 private int x,y,ticks,sinceReply,deck,colPage,rowPage,selected=-1;
 private int inspectDeck,inspectCell,platePage;private boolean inspectMode,previewSection;private Button previewToggle;private final java.util.List<Button> inspectButtons=new java.util.ArrayList<>();private LeadAcidLayout compiledPlan;private LeadAcidLayout.Compiled compiledResult;
 private LeadAcidLayout.Compiled compiled(LeadAcidLayout l){if(compiledPlan!=l){var c=l.compile(enclosure);compiledPlan=l;compiledResult=c;}return compiledResult;}
 private boolean layoutMode,materialsMode,diagnosticsMode;private Button deposit,withdraw,saveDraft;private LeadAcidLayout plan;private EditBox busbar;private Button tab;private EditBox creativeSoc;private Button setSoc;private final java.util.List<Button> layoutButtons=new java.util.ArrayList<>();
 private LeadAcidScreen(BlockPos pos,CompoundTag d){super(Component.literal(tr("title")));this.pos=pos;data=d;enclosure=LeadAcidDesign.Case.byId(d.getString("case"));reversed=d.getCompound("design").getBoolean("reversed");plan=LeadAcidNbt.readLayout(d.getCompound("design"),enclosure);}
 static void receive(LabNetwork.Panel p){var mc=Minecraft.getInstance();if(p.open())mc.setScreen(new LeadAcidScreen(p.pos(),p.data()));else if(mc.screen instanceof LeadAcidScreen s&&s.pos.equals(p.pos())){boolean changed=!s.data.getBoolean("configured")&&p.data().getBoolean("configured");s.data=p.data();s.sinceReply=0;if(changed)s.loadDesign();s.updateEditable();}}
 private static String tr(String key){return Component.translatable("ied.lead_studio.ui."+key).getString();}
 private boolean fresh(){return sinceReply<=100;}
 private boolean editable(){return fresh()&&data.getBoolean("editable")&&!data.getBoolean("configured")&&!data.getBoolean("invalidLeadSave");}
 private void updateEditable(){if(apply==null)return;apply.active=editable();polarity.active=editable();for(var f:fields)f.setEditable(editable());busbar.setEditable(editable());if(deposit!=null)deposit.active=editable();if(withdraw!=null)withdraw.active=fresh()&&data.getBoolean("editable");if(saveDraft!=null)saveDraft.active=editable();updateSocControls();}
 private void loadDesign(){var d=data.getCompound("design");plan=LeadAcidNbt.readLayout(d,enclosure);reversed=plan.design().reversed();if(busbar!=null){busbar.setValue(Integer.toString(plan.busbarMm2()));for(int i=0;i<8;i++)fields[i].setValue(Integer.toString(d.getInt(LeadAcidNbt.KEYS[i])));polarity.setMessage(Component.literal(reversed?"A - / B +":"A + / B -"));}}
 private LeadAcidLayout plan(){
   if(!editable())return plan;
   var d=design();int area;try{area=Integer.parseInt(busbar.getValue());}catch(NumberFormatException e){throw new IllegalArgumentException("Enter busbar area");}
   if(plan==null||!plan.design().equals(d)){plan=LeadAcidLayout.auto(d,enclosure,area);selected=-1;deck=colPage=rowPage=0;inspectDeck=inspectCell=platePage=0;}
   else if(plan.busbarMm2()!=area)plan=new LeadAcidLayout(d,area,plan.slots());
   return plan;
 }
 private void updateSocControls(){if(setSoc==null)return;boolean show=diagnosticsMode&&data.getBoolean("configured")&&data.getBoolean("creativeCommission")&&!data.getBoolean("failed");boolean isolated=data.getBoolean("isolated");creativeSoc.visible=show&&!isolated;setSoc.visible=show;setSoc.active=fresh()&&show&&!data.getBoolean("wired");creativeSoc.setEditable(fresh());setSoc.setMessage(Component.literal(isolated?tr("reset"):tr("soc")));}
 private void showTab(){
  for(var f:fields)f.visible=!layoutMode&&!materialsMode&&!diagnosticsMode&&!inspectMode;polarity.visible=!layoutMode&&!materialsMode&&!diagnosticsMode&&!inspectMode;
  busbar.visible=layoutMode;for(var b:layoutButtons)b.visible=layoutMode;deposit.visible=materialsMode;withdraw.visible=materialsMode;
  for(var b:inspectButtons)b.visible=inspectMode;
  previewToggle.visible=!layoutMode&&!materialsMode&&!diagnosticsMode&&!inspectMode;
  apply.visible=!diagnosticsMode&&!inspectMode;saveDraft.visible=!diagnosticsMode&&!inspectMode;apply.setWidth(layoutMode?74:148);apply.setMessage(Component.literal(layoutMode?tr("assemble"):tr("assemble_empty")));
  tab.setMessage(Component.literal(inspectMode?tr("layout"):layoutMode?tr("materials"):materialsMode?tr("metrics"):diagnosticsMode?tr("plates_tab"):tr("inspect")));updateSocControls();
 }
 private void nav(String name,int dx,int dy,int dz,int px,int py){layoutButtons.add(addRenderableWidget(Button.builder(Component.literal(name),b->{try{var g=LeadAcidLayout.grid(design(),enclosure);colPage=Math.max(0,Math.min((g.columns()-1)/12,colPage+dx));rowPage=Math.max(0,Math.min((g.rows()-1)/8,rowPage+dy));deck=Math.max(0,Math.min(g.decks()-1,deck+dz));}catch(IllegalArgumentException ignored){}}).bounds(x+px,y+py,36,18).build()));}

 @Override protected void init(){
  x=(width-W)/2;y=(height-H)/2;layoutButtons.clear();inspectButtons.clear();var d=data.getCompound("design");
  for(int i=0;i<8;i++){int fx=x+8+(i%2)*77,fy=y+37+(i/2)*28;var f=new EditBox(font,fx,fy,72,15,Component.literal(tr(LABELS[i])));f.setMaxLength(4);f.setValue(Integer.toString(d.getInt(LeadAcidNbt.KEYS[i])));fields[i]=f;addRenderableWidget(f);}
  polarity=addRenderableWidget(Button.builder(Component.literal(reversed?"A - / B +":"A + / B -"),b->{reversed=!reversed;b.setMessage(Component.literal(reversed?"A - / B +":"A + / B -"));}).bounds(x+8,y+145,148,18).build());
  apply=addRenderableWidget(Button.builder(Component.literal(tr("assemble_empty")),b->{try{var d0=plan();d0.compile(enclosure);LabNetwork.request(pos,true,LeadAcidNbt.write(d0));}catch(IllegalArgumentException ignored){}}).bounds(x+8,y+166,148,20).build());
  tab=addRenderableWidget(Button.builder(Component.literal(tr("inspect")),b->{if(inspectMode){inspectMode=false;layoutMode=true;}else if(layoutMode){layoutMode=false;materialsMode=true;}else if(materialsMode){materialsMode=false;diagnosticsMode=true;}else if(diagnosticsMode)diagnosticsMode=false;else inspectMode=true;showTab();}).bounds(x+249,y+3,62,18).build());
  previewToggle=addRenderableWidget(Button.builder(Component.literal(previewSection?tr("top"):tr("section")),b->{previewSection=!previewSection;b.setMessage(Component.literal(previewSection?tr("top"):tr("section")));}).bounds(x+166,y+177,144,12).build());
  inspectNav(tr("deck_prev"),8,155,()->{inspectDeck=Math.max(0,inspectDeck-1);});
  inspectNav(tr("deck_next"),63,155,()->{var l=plan();inspectDeck=Math.min(compiled(l).grid().decks()-1,inspectDeck+1);});
  inspectNav(tr("cell_prev"),8,173,()->selectInspect(-1));inspectNav(tr("cell_next"),63,173,()->selectInspect(1));
  inspectNav(tr("all"),166,155,()->platePage=0);inspectNav(tr("zoom"),221,155,()->{var d0=plan().design();int count=2*d0.positivePlates()+1;int pages=(count+15)/16;platePage=platePage==0?1:1+platePage%pages;});
  busbar=new EditBox(font,x+8,y+44,72,17,Component.literal(tr("busbar")));busbar.setMaxLength(5);busbar.setValue(Integer.toString(plan.busbarMm2()));addRenderableWidget(busbar);
  nav("X-", -1,0,0,8,75);nav("X+",1,0,0,46,75);nav("Z-",0,-1,0,8,95);nav("Z+",0,1,0,46,95);nav("Y-",0,0,-1,8,115);nav("Y+",0,0,1,46,115);
  layoutButtons.add(addRenderableWidget(Button.builder(Component.literal(tr("auto")),b->{try{if(editable()){plan=LeadAcidLayout.auto(design(),enclosure,Integer.parseInt(busbar.getValue()));selected=-1;deck=colPage=rowPage=0;}}catch(IllegalArgumentException ignored){}}).bounds(x+8,y+138,74,18).build()));
  deposit=addRenderableWidget(Button.builder(Component.literal(tr("deposit")),b->{var t=new CompoundTag();t.putBoolean("deposit",true);LabNetwork.request(pos,true,t);}).bounds(x+8,y+139,145,18).build());
  withdraw=addRenderableWidget(Button.builder(Component.literal(tr("withdraw")),b->{var t=new CompoundTag();t.putBoolean("withdraw",true);LabNetwork.request(pos,true,t);}).bounds(x+164,y+139,146,18).build());
  saveDraft=addRenderableWidget(Button.builder(Component.literal(tr("draft")),b->{try{var l=plan();l.compile(enclosure);var t=LeadAcidNbt.write(l);t.putBoolean("saveDraft",true);LabNetwork.request(pos,true,t);}catch(IllegalArgumentException ignored){}}).bounds(x+164,y+H-22,81,18).build());
  creativeSoc=new EditBox(font,x+8,y+173,48,15,Component.literal(tr("creative_soc")));creativeSoc.setValue("50");creativeSoc.setMaxLength(6);addRenderableWidget(creativeSoc);
  setSoc=addRenderableWidget(Button.builder(Component.literal(tr("soc")),b->{try{var t=new CompoundTag();if(data.getBoolean("isolated"))t.putBoolean("resetNumericalFault",true);else t.putDouble("creativeSoc",Double.parseDouble(creativeSoc.getValue().replace(',','.'))/100);LabNetwork.request(pos,true,t);}catch(NumberFormatException ignored){}}).bounds(x+60,y+173,130,15).build());
  addRenderableWidget(Button.builder(Component.literal(tr("close")),b->onClose()).bounds(x+249,y+H-22,62,18).build());updateEditable();showTab();
 }
 private void inspectNav(String text,int bx,int by,Runnable action){inspectButtons.add(addRenderableWidget(Button.builder(Component.literal(text),b->{try{action.run();}catch(IllegalArgumentException ignored){}}).bounds(x+bx,y+by,52,18).build()));}
 private void selectInspect(int delta){platePage=0;var l=plan();var slots=l.slots();inspectCell=Math.max(0,Math.min(slots.length-1,inspectCell+delta));inspectDeck=compiled(l).grid().y(slots[inspectCell]);}
 private void renderInspect(GuiGraphics g){
  try{var l=plan();var c=compiled(l);var d=l.design();var slots=l.slots();inspectCell=Math.min(inspectCell,slots.length-1);inspectDeck=Math.min(inspectDeck,c.grid().decks()-1);
   g.drawString(font,"TOP / deck "+(inspectDeck+1)+" of "+c.grid().decks(),x+8,y+30,FG,false);
   g.drawString(font,"SECTION / cell "+(inspectCell+1)+" of "+slots.length,x+164,y+30,FG,false);
   LeadAcidVisual.overview(g,font,l,c,enclosure,x+8,y+42,146,92,inspectDeck,inspectCell,data.getBoolean("configured"));
   LeadAcidVisual.section(g,font,d,x+164,y+42,146,92,platePage);
   draw(g,"String "+(inspectCell/d.series()+1)+" / series "+(inspectCell%d.series()+1),x+8,y+137,MUTED);
   draw(g,"Width "+d.widthCm()+" / height "+d.heightCm()+" cm",x+8,y+146,MUTED);
   draw(g,"Pb/PbO2 "+(d.positivePlates()+1)+" / "+d.positivePlates(),x+164,y+137,FG);
   draw(g,"Plate "+d.thicknessMm()+" / gap "+d.separatorMm()+" mm",x+164,y+146,MUTED);
   draw(g,platePage==0?"All plates / zoom for detail":"Plate group "+platePage+" / "+((2*d.positivePlates()+16)/16),x+166,y+176,MUTED);
  }catch(IllegalArgumentException ex){draw(g,"Invalid design: "+ex.getMessage(),x+8,y+45,BAD);}
 }
 private LeadAcidDesign design(){int[] v=new int[8];for(int i=0;i<8;i++){try{v[i]=Integer.parseInt(fields[i].getValue());}catch(NumberFormatException e){throw new IllegalArgumentException("Enter integer values");}}return new LeadAcidDesign(v[0],v[1],v[2],v[3],v[4],v[5],v[6],v[7],reversed);}
 private void meterRow(GuiGraphics g,int dy,String a,String b){
  g.fill(x+6,y+dy-2,x+W-6,y+dy+10,((dy/13)%2==0)?0xff293940:0xff24323a);
  draw(g,a,x+9,y+dy,FG);draw(g,b,x+166,y+dy,FG);
 }
 private String value(String k){return n(data.getDouble(k));}
 private String measured(String k){return data.getBoolean("measured")?value(k):"--";}
 private void renderDiagnostics(GuiGraphics g){
  if(!data.getBoolean("configured")){g.drawString(font,tr("unassembled_diag"),x+8,y+35,MUTED,false);return;}
  g.drawString(font,tr("telemetry"),x+8,y+31,MUTED,false);
  meterRow(g,45,"Nominal "+value("nominalV")+" V","Terminal "+measured("voltage")+" V");
  meterRow(g,58,"OCV "+value("ocv")+" V","Current out "+measured("current")+" A");
  meterRow(g,71,"Power out "+measured("power")+" W","R0 "+n(data.getDouble("resistance")*1000)+" mOhm");
  meterRow(g,84,"Polarization "+value("polarization")+" V","Temp "+value("temperature")+" C");
  meterRow(g,97,"Capacity "+value("capacity")+" Ah","Remaining "+value("remainingAh")+" Ah");
  meterRow(g,110,"Chemical "+n(data.getDouble("chemicalJ")/3600)+" Wh","RC "+value("rcJ")+" J");
  meterRow(g,123,"Heat "+n(data.getDouble("heatJ")/3600)+" Wh","Net out "+n(data.getDouble("terminalJ")/3600)+" Wh");
  meterRow(g,136,"Charge rating "+value("chargeV")+" V","Cutoff rating "+value("cutV")+" V");
  meterRow(g,149,"Charge "+value("maxCharge")+" A","Continuous "+value("continuous")+" A");
  meterRow(g,162,"Cycles "+value("cycles"),"dt "+n(data.getDouble("dt")*1000)+" ms");
  String fault=data.getString("fault");if(!fault.isEmpty())draw(g,fault,x+8,y+176,BAD);
 }
 private void renderMaterials(GuiGraphics g){
  g.drawString(font,tr("material"),x+8,y+31,MUTED,false);g.drawString(font,tr("required"),x+171,y+31,MUTED,false);g.drawString(font,tr("staged"),x+249,y+31,MUTED,false);
  try{
   int[] need=LeadAcidMaterial.requirements(plan(),enclosure),stock=data.getIntArray("stock");boolean free=data.getBoolean("freeBuild"),built=data.getBoolean("configured");
   for(var m:LeadAcidMaterial.values()){int i=m.ordinal(),yy=y+45+i*14,have=i<stock.length?stock[i]:0;
    g.fill(x+6,yy-2,x+W-6,yy+11,i%2==0?0xff293940:0xff24323a);draw(g,m.label+" ("+m.unit+")",x+9,yy,FG);
    g.drawString(font,Integer.toString(need[i]),x+174,yy,FG,false);g.drawString(font,Integer.toString(have),x+250,yy,free||built||have>=need[i]?OK:BAD,false);
   }
   g.drawString(font,built?tr("built_note"):free?tr("creative_note"):tr("survival_note"),x+8,y+126,MUTED,false);
  }catch(IllegalArgumentException ex){draw(g,"Invalid layout / "+ex.getMessage(),x+8,y+48,BAD);}
 }
 private void renderLayout(GuiGraphics g){
  g.drawString(font,tr("busbar"),x+8,y+31,MUTED,false);
  int gx=x+92,gy=y+45;
  g.fill(gx-2,gy-2,gx+206,gy+138,0xff111a20);
  try{
   var l=plan();var grid=LeadAcidLayout.grid(l.design(),enclosure);var a=l.slots();
   g.drawString(font,"Deck "+(deck+1)+"/"+grid.decks()+" | X "+(colPage*12+1)+" Z "+(rowPage*8+1),gx,y+31,FG,false);
   for(int iz=0;iz<8;iz++)for(int ix=0;ix<12;ix++){int cx=colPage*12+ix,cz=rowPage*8+iz;if(cx>=grid.columns()||cz>=grid.rows())continue;
    int slot=grid.slot(cx,cz,deck),at=-1;for(int j=0;j<a.length;j++)if(a[j]==slot){at=j;break;}
    int ax=gx+ix*17,az=gy+iz*17;
    g.fill(ax,az,ax+16,az+16,at<0?0xff26343c:at==selected?0xffe7ad62:((at/l.design().series())%2==0?0xff4c8192:0xff716e99));
    if(at>=0){String v=Integer.toString(at+1);if(font.width(v)<=16)g.drawString(font,v,ax+(16-font.width(v))/2,az+4,FG,false);}
   }
   var c=compiled(l);draw(g,"Cu "+n(c.bridgeMetres())+" m / "+n(c.copperKg())+" kg",x+166,y+183,OK);
   g.drawString(font,tr("move_note"),x+8,y+220,MUTED,false);
  }catch(IllegalArgumentException ex){draw(g,ex.getMessage()==null?"Invalid layout":ex.getMessage(),gx,gy+4,BAD);}
 }
 @Override public boolean mouseClicked(double mx,double my,int button){
  if(super.mouseClicked(mx,my,button))return true;
  if(inspectMode&&button==0&&mx>=x+8&&mx<x+154&&my>=y+42&&my<y+134){try{var l=plan();int cell=LeadAcidVisual.hit(l,compiled(l),enclosure,x+8,y+42,146,92,inspectDeck,mx,my);if(cell>=0){inspectCell=cell;platePage=0;}}catch(IllegalArgumentException ignored){}return true;}
  if(!layoutMode||!editable()||button!=0||mx<x+92||mx>=x+296||my<y+45||my>=y+181)return false;
  try{
   var l=plan();var g=LeadAcidLayout.grid(l.design(),enclosure);int cx=colPage*12+(int)(mx-x-92)/17,cz=rowPage*8+(int)(my-y-45)/17;
   if(cx>=g.columns()||cz>=g.rows()||deck>=g.decks())return true;
   int slot=g.slot(cx,cz,deck);int[] a=l.slots();
   if(selected>=0){plan=l.move(selected,slot);selected=-1;}else for(int i=0;i<a.length;i++)if(a[i]==slot){selected=i;break;}
   return true;
  }catch(IllegalArgumentException e){return true;}
 }
 private String n(double v){return String.format(Locale.ROOT,"%.2f",v);}
 private void draw(GuiGraphics g,String t,int px,int py,int color){g.drawString(font,font.plainSubstrByWidth(t,150),px,py,color,false);}
 @Override public void tick(){super.tick();if(++sinceReply==101)updateEditable();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
 @Override public boolean isPauseScreen(){return false;}
 @Override public void render(GuiGraphics g,int mx,int my,float partial){
  renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff62727e);g.fill(x,y,x+W,y+H,0xff202c34);g.fill(x,y,x+W,y+24,0xff3b4c58);
  g.drawString(font,font.plainSubstrByWidth(title.getString(),155),x+8,y+8,FG,false);String status=!fresh()?tr("stale"):data.getBoolean("configured")?data.getString("state"):data.getBoolean("invalidLeadSave")?tr("invalid"):tr("open");g.drawString(font,status,x+242-font.width(status),y+8,(data.getBoolean("failed")||data.getBoolean("isolated"))&&data.getBoolean("configured")?BAD:OK,false);
  if(inspectMode){renderInspect(g);}else if(diagnosticsMode){renderDiagnostics(g);}else if(materialsMode){renderMaterials(g);}else if(layoutMode){renderLayout(g);}else{
  for(int i=0;i<8;i++)g.drawString(font,font.plainSubstrByWidth(tr(LABELS[i]),74),x+8+(i%2)*77,y+27+(i/2)*28,MUTED,false);
  int px=x+166,py=y+30;g.fill(px,py,px+144,py+66,0xff101a20);
  try{
   var l=plan();var d=l.design();var compiled=compiled(l);var r=compiled.geometry();var p=compiled.profile();
   if(previewSection)LeadAcidVisual.section(g,font,d,px,py,144,66,0);else LeadAcidVisual.overview(g,font,l,compiled,enclosure,px,py,144,66,0,-1,data.getBoolean("configured"));
   draw(g,d.series()+"S "+d.parallel()+"P / "+(d.series()*d.parallel())+" compartments",px,py+70,OK);
   draw(g,n(p.nominalV)+" V | "+n(p.ah)+" Ah",px,py+81,FG);
   draw(g,n(p.nominalWh()/1000)+" kWh nominal",px,py+92,FG);
   draw(g,n(r.electrolyteLitres())+" L / "+n(p.massKg)+" kg",px,py+103,FG);
   draw(g,"Volume "+n(r.occupiedFraction()*100)+"% / R "+n(p.r0*1000)+" mOhm",px,py+114,FG);
   g.fill(px,py+126,px+144,py+133,0xff101a20);g.fill(px,py+126,px+(int)(144*Math.min(1,r.occupiedFraction())),py+133,OK);
   int y0=py+137;draw(g,enclosure.width+" x "+enclosure.height+" x "+enclosure.depth+" m enclosure",px,y0,MUTED);
  }catch(IllegalArgumentException ex){draw(g,tr("invalid_design"),px,py+70,BAD);String msg=ex.getMessage();if(msg!=null){int at=0;for(int j=0;j<4&&at<msg.length();j++){String line=font.plainSubstrByWidth(msg.substring(at),144);if(line.isEmpty())break;draw(g,line,px,py+82+j*11,BAD);at+=line.length();}}}
  }
  g.fill(x+6,y+190,x+W-6,y+211,0xff162128);
  if(data.getBoolean("configured")){
   int charge=(int)(Math.max(0,Math.min(1,data.getDouble("soc")))*150);g.fill(x+8,y+211,x+158,y+213,0xff35434b);if(charge>0)g.fill(x+8,y+211,x+8+charge,y+213,OK);
   draw(g,"SOC "+n(data.getDouble("soc")*100)+"% / SOH "+n(data.getDouble("soh")*100)+"%",x+9,y+192,OK);
   draw(g,"V "+measured("voltage")+" / A "+measured("current"),x+166,y+192,FG);
   draw(g,"Temp "+n(data.getDouble("temperature"))+" C / damage "+n(data.getDouble("damage")*100)+"%",x+9,y+202,data.getDouble("damage")>0||data.getDouble("temperature")>=50?BAD:FG);
   draw(g,"Power "+measured("power")+" W",x+166,y+202,FG);
  }else g.drawString(font,font.plainSubstrByWidth(tr("unassembled"),W-18),x+9,y+197,MUTED,false);
  if(!layoutMode)g.drawString(font,inspectMode?tr("pack_note"):diagnosticsMode?tr("no_protection"):tr("initial"),x+8,y+220,MUTED,false);
  super.render(g,mx,my,partial);
 }
    void graphicalFixtureTab(int selected){if(!NativePreviewPolicy.clientSmokeEnabled())throw new IllegalStateException("fixture only");inspectMode=selected==1;layoutMode=selected==2;materialsMode=selected==3;diagnosticsMode=selected==4;showTab();}
}
