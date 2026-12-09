package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;
import java.util.ArrayList;

/** Manufactured-cell engineering studio. Same five functional views as lead-acid,
 * but sealed cell geometry, group telemetry and material inventory are distinct. */
final class CellPackScreen extends Screen {
    private static final int W=330,H=232,FG=0xffdce8ed,MUTED=0xff9aacb6,OK=0xff8edab1,BAD=0xffff9985;
    private enum Tab { DESIGN, INSPECT, LAYOUT, MATERIALS, METRICS, BMS, CURVE }
    private final BlockPos pos;private CompoundTag data;private CellPackDesign design;
    private Tab tab=Tab.DESIGN;private int x,y,ticks,sinceReply,deck,colPage,rowPage,selected=-1,inspectGroup;
    private String error="";private EditBox[] fields;private EditBox soc;
    private Button reverse,assemble,draft,deposit,withdraw,setSoc,bmsInstall,bmsPower,bmsBalance,bmsApply,bmsReset;
    private EditBox bmsG;
    private boolean wantEnabled,wantBalance;
    private final java.util.List<Button> nav=new ArrayList<>();
    private CellPackScreen(BlockPos pos,CompoundTag data){super(Component.literal(data.getString("chemistry")+tr("title")));this.pos=pos;this.data=data;design=CellPackNbt.design(data.getCompound("design"));}
    static void receive(LabNetwork.Panel m){
        var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new CellPackScreen(m.pos(),m.data()));
        else if(mc.screen instanceof CellPackScreen s&&s.pos.equals(m.pos())){
            boolean built=!s.data.getBoolean("configured")&&m.data().getBoolean("configured");
            boolean installed=!s.data.getBoolean("bmsInstalled")&&m.data().getBoolean("bmsInstalled");s.data=m.data();s.sinceReply=0;
            if(installed){s.wantEnabled=s.data.getBoolean("bmsEnabled");s.wantBalance=s.data.getBoolean("bmsBalance");if(s.bmsG!=null)s.bmsG.setValue(n(s.data.getDouble("bmsConductance")));}
            if(built){s.design=CellPackNbt.design(m.data().getCompound("design"));s.fillFields();}s.visibility();
        }
    }
    private static String tr(String key){return Component.translatable("ied.cell_studio.ui."+key).getString();}
    private boolean fresh(){return sinceReply<=100;}
    private boolean editable(){return fresh()&&data.getBoolean("editable")&&!data.getBoolean("configured");}
    private static String n(double d){return String.format(Locale.ROOT,"%.3f",d);}
    private void text(GuiGraphics g,String a,int dx,int dy,int c){g.drawString(font,font.plainSubstrByWidth(a,W-dx-8),x+dx,y+dy,c,false);}
    private Button button(String t,int dx,int dy,int w,Runnable r){var b=addRenderableWidget(Button.builder(Component.literal(t),v->r.run()).bounds(x+dx,y+dy,w,18).build());b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(t)));return b;}
    private void command(String key){if(!fresh()||!data.getBoolean("editable"))return;var t=new CompoundTag();t.putBoolean(key,true);LabNetwork.request(pos,true,t);}
    private boolean filling;
    private void fillFields(){if(fields==null)return;filling=true;try{int[] vals={design.series(),design.parallel(),design.clearanceMm(),design.busbarMm2()};for(int i=0;i<4;i++)fields[i].setValue(Integer.toString(vals[i]));}finally{filling=false;}}
    private boolean applyFields(){
        if(!editable()||fields==null)return true;
        try{
            int s=Integer.parseInt(fields[0].getValue()),p=Integer.parseInt(fields[1].getValue()),cl=Integer.parseInt(fields[2].getValue()),cu=Integer.parseInt(fields[3].getValue());
            if(s==design.series()&&p==design.parallel()&&cl==design.clearanceMm()){
                var next=new CellPackDesign(design.chemistry(),design.enclosure(),s,p,cl,cu,design.reversed(),design.slots());next.compile();design=next;
            }else{var next=CellPackDesign.auto(design.chemistry(),design.enclosure(),s,p,cl,cu,design.reversed());next.compile();design=next;deck=colPage=rowPage=0;selected=-1;}
            error="";return true;
        }catch(IllegalArgumentException ex){error=tr("geometry")+ex.getMessage();return false;}
    }
    private void switchTab(Tab to){if(tab==Tab.DESIGN&&!applyFields())return;tab=to;error="";visibility();}
    private void visibility(){
        if(fields==null)return;boolean editing=editable(),geom=tab==Tab.DESIGN,lay=tab==Tab.LAYOUT,ins=tab==Tab.INSPECT,mat=tab==Tab.MATERIALS,met=tab==Tab.METRICS;
        for(var f:fields){f.setVisible(geom);f.setEditable(editing);}
        reverse.visible=geom;reverse.active=editing;
        assemble.visible=geom||lay||mat;assemble.active=editing;draft.visible=geom||lay;draft.active=editing;
        deposit.visible=mat;deposit.active=editing;withdraw.visible=mat;withdraw.active=fresh()&&data.getBoolean("editable");
        for(int i=0;i<nav.size();i++){nav.get(i).visible=i<7?lay:ins;nav.get(i).active=i!=6||editing;}
        boolean commission=met&&data.getBoolean("configured")&&data.getBoolean("creativeCommission")&&!data.getBoolean("failed");
        soc.setVisible(commission&&!data.getBoolean("isolated"));setSoc.visible=commission;setSoc.active=fresh()&&commission&&!data.getBoolean("wired");soc.setEditable(fresh());
        setSoc.setMessage(Component.literal(data.getBoolean("isolated")?tr("reset_numeric"):tr("set_soc")));
        reverse.setMessage(Component.literal(design.reversed()?"A - / B +":"A + / B -"));
        if(bmsInstall!=null){
            boolean b=tab==Tab.BMS,installed=data.getBoolean("bmsInstalled"),control=fresh()&&b&&installed&&data.getBoolean("editable")&&!data.getBoolean("wired");
            bmsInstall.visible=b&&!installed;bmsInstall.active=fresh()&&data.getBoolean("configured")&&data.getBoolean("editable")&&!data.getBoolean("wired");
            bmsPower.visible=bmsBalance.visible=bmsApply.visible=bmsReset.visible=b&&installed;bmsG.setVisible(b&&installed);
            bmsPower.active=bmsBalance.active=bmsApply.active=bmsReset.active=control;bmsG.setEditable(control);
            bmsPower.setMessage(Component.literal(wantEnabled?tr("prot_on"):tr("prot_off")));bmsBalance.setMessage(Component.literal(wantBalance?tr("balance_on"):tr("balance_off")));
        }
    }
    private void send(boolean save){
        if(!editable()||!applyFields())return;
        var t=CellPackNbt.design(design);if(save)t.putBoolean("saveDraft",true);LabNetwork.request(pos,true,t);
    }
    private void page(int dx,int dz,int dy){var g=design.compile().grid();colPage=Math.max(0,Math.min((g.columns()-1)/12,colPage+dx));rowPage=Math.max(0,Math.min((g.rows()-1)/7,rowPage+dz));deck=Math.max(0,Math.min(g.decks()-1,deck+dy));}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;nav.clear();
        int i=0;for(var t:Tab.values()){final Tab choice=t;button(tr("tab_"+t.name().toLowerCase(Locale.ROOT)),6+i++*45,24,44,()->switchTab(choice));}
        fields=new EditBox[4];String[] labels={"Series","Parallel",tr("clearance"),tr("busbar")};
        for(i=0;i<4;i++){var f=new EditBox(font,x+8,y+66+i*31,112,17,Component.literal(labels[i]));f.setMaxLength(5);fields[i]=f;addRenderableWidget(f);}
        fillFields();for(var f:fields)f.setResponder(v->{if(tab==Tab.DESIGN&&!filling)applyFields();});
        reverse=button("A + / B -",8,187,112,()->{if(applyFields()){design=new CellPackDesign(design.chemistry(),design.enclosure(),design.series(),design.parallel(),design.clearanceMm(),design.busbarMm2(),!design.reversed(),design.slots());visibility();}});
        assemble=button(tr("assemble"),8,211,125,()->send(false));draft=button(tr("draft"),137,211,88,()->send(true));
        deposit=button(tr("deposit"),8,183,125,()->command("deposit"));withdraw=button(tr("withdraw"),137,183,125,()->command("withdraw"));
        nav.add(button("X-",8,52,33,()->page(-1,0,0)));nav.add(button("X+",43,52,33,()->page(1,0,0)));
        nav.add(button("Z-",80,52,33,()->page(0,-1,0)));nav.add(button("Z+",115,52,33,()->page(0,1,0)));
        nav.add(button("Y-",152,52,33,()->page(0,0,-1)));nav.add(button("Y+",187,52,33,()->page(0,0,1)));
        nav.add(button(tr("auto"),228,52,94,()->{design=CellPackDesign.auto(design.chemistry(),design.enclosure(),design.series(),design.parallel(),design.clearanceMm(),design.busbarMm2(),design.reversed());selected=-1;}));
        nav.add(button(tr("prev_group"),8,183,72,()->inspectGroup=Math.max(0,inspectGroup-1)));nav.add(button(tr("next_group"),84,183,72,()->inspectGroup=Math.min(design.series()-1,inspectGroup+1)));
        soc=new EditBox(font,x+8,y+190,49,17,Component.literal("SOC"));soc.setValue("50");addRenderableWidget(soc);
        setSoc=button(tr("set_soc"),62,190,140,()->{try{if(data.getBoolean("isolated")){command("resetNumericalFault");return;}var t=new CompoundTag();t.putDouble("creativeSoc",Double.parseDouble(soc.getValue().replace(',','.'))/100);LabNetwork.request(pos,true,t);}catch(NumberFormatException ex){error=tr("invalid_soc");}});
        wantEnabled=data.getBoolean("bmsEnabled");wantBalance=data.getBoolean("bmsBalance");
        bmsInstall=button(tr("install"),8,179,138,()->command("installBms"));
        bmsPower=button(tr("prot_on"),8,126,115,()->{wantEnabled=!wantEnabled;visibility();});
        bmsBalance=button(tr("balance_on"),8,147,115,()->{wantBalance=!wantBalance;visibility();});
        bmsG=new EditBox(font,x+164,y+147,72,17,Component.literal("Conductance S"));bmsG.setValue(n(data.getDouble("bmsConductance")));addRenderableWidget(bmsG);
        bmsApply=button(tr("apply_bms"),8,180,95,()->{try{var t=new CompoundTag();t.putBoolean("configureBms",true);t.putBoolean("enabled",wantEnabled);t.putBoolean("balance",wantBalance);t.putDouble("conductance",Double.parseDouble(bmsG.getValue().replace(',','.')));LabNetwork.request(pos,true,t);}catch(NumberFormatException e){error=tr("invalid_balance");}});
        bmsReset=button(tr("reset"),111,180,95,()->command("resetBms"));
        button(tr("close"),255,211,67,()->onClose());visibility();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(++sinceReply==101)visibility();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    private int slotAt(double mx,double my){
        var gr=design.compile().grid();int a=(int)Math.floor((mx-x-10)/19),b=(int)Math.floor((my-y-86)/16);
        if(a<0||a>=12||b<0||b>=7||a+colPage*12>=gr.columns()||b+rowPage*7>=gr.rows())return -1;
        return a+colPage*12+gr.columns()*(b+rowPage*7+gr.rows()*deck);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(tab==Tab.LAYOUT&&editable()&&button==0&&mx>=x+10&&mx<x+238&&my>=y+86&&my<y+198){
            int slot=slotAt(mx,my);if(slot>=0){var slots=design.slots();if(selected>=0){try{var next=design.move(selected,slot);next.compile();design=next;error="";}catch(IllegalArgumentException e){error=e.getMessage();}selected=-1;}else for(int j=0;j<slots.length;j++)if(slots[j]==slot){selected=j;break;}return true;}
        }
        return super.mouseClicked(mx,my,button);
    }
    private int accent(){return switch(design.chemistry()){case LI_ION->0xff5795d4;case NMC->0xffad7548;case LFP->0xff69b687;case LTO->0xff6087aa;case NICD->0xffd1a34a;case NIMH->0xffaab6bf;case SODIUM_ION->0xff6ab9a4;default->OK;};}
    private void designView(GuiGraphics g){
        String[] labels={tr("series"),tr("cells"),tr("clearance"),tr("busbar")};for(int i=0;i<4;i++)text(g,labels[i],8,54+i*31,MUTED);
        var p=design.compile();var size=CellPackDesign.cellSize(design.chemistry());text(g,design.chemistry().reference,134,53,accent());
        text(g,size.form()+" / "+p.cells()+tr("cells_suffix"),134,67,FG);text(g,n(p.nominalV())+" V / "+n(p.ah())+" Ah",134,82,FG);
        text(g,n(p.nominalV()*p.ah()/1000)+" kWh nominal",134,97,FG);text(g,n(p.massKg())+" kg / "+n(p.occupiedFraction()*100)+"% occupied",134,112,FG);
        text(g,"Cu "+n(p.copperM())+" m / "+n(p.copperKg())+" kg",134,127,FG);text(g,"Bus R "+n(p.busbarR()*1000)+" mOhm",134,142,FG);
        text(g,tr("cell")+n(size.x()*1000)+" x "+n(size.y()*1000)+" x "+n(size.z()*1000)+" mm",134,157,MUTED);
        var reference=CellReferenceData.of(design.chemistry());
        text(g,reference.referenceEvidence(),134,173,MUTED);
    }
    private void inspect(GuiGraphics g){
        inspectGroup=Math.min(inspectGroup,design.series()-1);
        text(g,tr("group")+(inspectGroup+1)+"/"+design.series()+" | "+design.parallel()+" parallel cells",8,54,FG);
        var f=CellPackDesign.cellSize(design.chemistry());int xx=x+10,yy=y+70;
        g.fill(xx,yy,xx+142,yy+105,0xff101a20);
        if(f.form()==CellPackDesign.Form.CYLINDRICAL){
            for(int i=0;i<Math.min(5,design.parallel());i++){int a=xx+9+i*25;g.fill(a,yy+12,a+20,yy+92,accent());g.fill(a+2,yy+13,a+5,yy+91,0xffc1d0db);g.fill(a+6,yy+8,a+14,yy+12,0xffc0c8cc);g.fill(a,yy+89,a+20,yy+92,0xff323c42);}
        }else{
            for(int i=0;i<Math.min(4,design.parallel());i++){int a=xx+8+i*33;g.fill(a,yy+15,a+29,yy+91,accent());g.fill(a+2,yy+18,a+5,yy+89,0xffced7de);g.fill(a+4,yy+10,a+11,yy+15,0xffd94b43);g.fill(a+18,yy+10,a+25,yy+15,0xff161c22);if(f.form()==CellPackDesign.Form.VENTED)g.fill(a+12,yy+8,a+17,yy+14,0xffe2d9b9);}
        }
        text(g,f.form().toString(),164,72,accent());text(g,tr("nominal")+n(design.compile().group().nominalV)+" V",164,85,FG);
        var list=data.getList("groups",10);if(inspectGroup<list.size()){
            var c=list.getCompound(inspectGroup);text(g,"SOC "+n(c.getDouble("soc")*100)+"%",164,100,FG);text(g,"SOH "+n(c.getDouble("soh")*100)+"%",164,114,FG);
            text(g,"Temp "+n(c.getDouble("temperature"))+" C",164,128,FG);text(g,tr("damage")+n(c.getDouble("damage")*100)+"%",164,142,c.getBoolean("failed")?BAD:FG);
            text(g,tr("cycles")+n(c.getDouble("cycles")),164,156,FG);
            text(g,"OCV "+n(c.getDouble("ocv"))+" V",164,170,FG);
            text(g,"R "+n(c.getDouble("resistance")*1000)+" mOhm",164,184,FG);
            if(c.contains("terminalV",99))text(g,n(c.getDouble("terminalV"))+" V / "+n(c.getDouble("current"))+" A",164,197,accent());
        }else text(g,tr("unassembled"),164,100,MUTED);
    }
    private void layoutView(GuiGraphics g){
        var gr=design.compile().grid();var slots=design.slots();text(g,tr("deck")+(deck+1)+"/"+gr.decks()+" X "+(colPage*12+1)+" Z "+(rowPage*7+1),8,74,MUTED);
        var occupied=new java.util.HashMap<Integer,Integer>();
        for(int j=0;j<slots.length;j++)occupied.put(slots[j],j);
        for(int b=0;b<7;b++)for(int a=0;a<12;a++){
            int ix=a+colPage*12,iz=b+rowPage*7;if(ix>=gr.columns()||iz>=gr.rows())continue;
            int s=ix+gr.columns()*(iz+gr.rows()*deck),xx=x+10+a*19,yy=y+86+b*16;int at=occupied.getOrDefault(s,-1);
            g.fill(xx,yy,xx+17,yy+14,at==selected&&at>=0?0xffefc66b:at>=0?accent():0xff101a20);
            if(at>=0){String n=Integer.toString(at/design.parallel()+1);if(font.width(n)<=16)g.drawString(font,n,xx+1,yy+3,0xff101a20,false);}
        }
        text(g,tr("select"),246,90,FG);text(g,tr("move"),246,103,MUTED);text(g,tr("swap"),246,116,MUTED);
        text(g,selected<0?tr("none"):tr("cell")+(selected+1),246,132,FG);
    }
    private void materials(GuiGraphics g){
        var requirements=CellPackMaterials.requirements(design);
        int[] required={requirements.cells(),requirements.copperBundles(),requirements.insulationBundles(),requirements.supportBundles()},stock=data.getIntArray("stock");
        String[] labels={tr("manufactured"),tr("copper"),tr("insulation"),tr("supports")};
        text(g,tr("material"),8,53,MUTED);text(g,tr("required"),175,53,MUTED);text(g,tr("staged"),253,53,MUTED);
        for(int i=0;i<4;i++){int yy=70+i*24;int have=i<stock.length?stock[i]:0;text(g,labels[i],8,yy,FG);text(g,Integer.toString(required[i]),175,yy,FG);text(g,Integer.toString(have),253,yy,have>=required[i]||data.getBoolean("freeBuild")?OK:BAD);}
        text(g,data.getBoolean("configured")?tr("locked"):data.getBoolean("freeBuild")?tr("creative"):tr("survival"),8,169,MUTED);
    }
    private String m(String key){return data.getBoolean("measured")?n(data.getDouble(key)):"--";}
    private String v(String key){return n(data.getDouble(key));}
    private void metrics(GuiGraphics g){
        if(!data.getBoolean("configured")){text(g,tr("telemetry"),8,55,MUTED);return;}
        String[][] rows={{"Nominal "+v("nominalV")+" V","Terminal "+m("voltage")+" V"},{"OCV "+v("ocv")+" V",tr("current")+m("current")+" A"},{tr("power")+m("power")+" W","R0 "+n(data.getDouble("resistance")*1000)+" mOhm"},{"SOC "+n(data.getDouble("soc")*100)+"%","Max SOC "+n(data.getDouble("maxSOC")*100)+"%"},{"SOH "+n(data.getDouble("soh")*100)+"%","Temp "+v("temperature")+" C"},{tr("capacity")+v("capacity")+" Ah",tr("remaining")+v("remainingAh")+" Ah"},{tr("polarization")+v("polarization")+" V","RC "+v("rcJ")+" J"},{tr("chemical")+n(data.getDouble("chemicalJ")/3600)+" Wh",tr("heat")+n(data.getDouble("heatJ")/3600)+" Wh"},{tr("net")+n(data.getDouble("terminalJ")/3600)+" Wh",tr("cycles")+v("cycles")},{tr("charge")+v("chargeV")+" V",tr("cutoff")+v("cutV")+" V"},{tr("charge")+v("maxCharge")+" A",tr("continuous")+v("continuous")+" A"},{tr("damage")+n(data.getDouble("damage")*100)+"%","dt "+(data.getBoolean("measured")?n(data.getDouble("dt")*1000):"--")+" ms"}};
        for(int i=0;i<rows.length;i++){text(g,rows[i][0],8,49+i*11,FG);text(g,rows[i][1],170,49+i*11,FG);}
    }
    private static void pixelLine(GuiGraphics g,int x0,int y0,int x1,int y1,int color){
        int dx=Math.abs(x1-x0),sx=x0<x1?1:-1,dy=-Math.abs(y1-y0),sy=y0<y1?1:-1,err=dx+dy;
        while(true){g.fill(x0,y0,x0+1,y0+1,color);if(x0==x1&&y0==y1)break;int twice=2*err;if(twice>=dy){err+=dy;x0+=sx;}if(twice<=dx){err+=dx;y0+=sy;}}
    }
    private void curveView(GuiGraphics g){
        var compiled=design.compile();var profile=compiled.group();
        int left=x+44,top=y+68,w=266,h=105;
        double highest=Math.max(profile.chargeV,profile.voltage(1))*1.05;
        double testA=Math.min(profile.ah*.2,compiled.continuousA());
        text(g,"Model voltage per series group / 25 C / 100% SOH",8,45,MUTED);
        text(g,CellReferenceData.of(design.chemistry()).standard(),8,56,MUTED);
        g.fill(left,top,left+w+1,top+h+1,0xff101a20);
        for(int j=0;j<=4;j++){
            int yy=top+h-j*h/4;g.fill(left,yy,left+w,yy+1,0xff394c56);
            text(g,String.format(Locale.ROOT,"%.2f",highest*j/4),5,yy-y-4,MUTED);
        }
        for(int j=0;j<=4;j++){
            int xx=left+j*w/4;g.fill(xx,top,xx+1,top+h,0xff394c56);
            text(g,(j*25)+"%",xx-x-7,top+h-y+4,MUTED);
        }
        int lastY=top+h,loadedY=top+h;
        for(int j=0;j<=100;j++){
            double soc=j/100.0,ocv=profile.voltage(soc);
            double v=Math.max(0,ocv-testA*(profile.resistance(soc,25,1)+profile.r1+compiled.busbarR()/design.series()));
            int yy=top+h-(int)Math.round(h*ocv/highest),ly=top+h-(int)Math.round(h*v/highest),xx=left+j*w/100;
            if(j>0){int prev=left+(j-1)*w/100;pixelLine(g,prev,lastY,xx,yy,accent());pixelLine(g,prev,loadedY,xx,ly,0xffe9c575);}
            lastY=yy;loadedY=ly;
        }
        text(g,"OCV (model)",8,192,accent());text(g,"Steady load "+n(testA)+" A",119,192,0xffe9c575);
        double ambient=data.getDouble("ambient");
        double available=CellPackPerformance.accessibleFraction(profile,testA,ambient,1,compiled.busbarR()/design.series());
        text(g,"At "+n(ambient)+" C: estimated usable "+n(available*100)+"% (fixed load)",8,204,MUTED);
        text(g,CellReferenceData.of(design.chemistry()).certificateScope(),8,220,MUTED);
    }
    private void bmsView(GuiGraphics g){
        boolean installed=data.getBoolean("bmsInstalled");
        text(g,installed?tr("installed"):tr("bare"),8,54,installed?OK:MUTED);
        text(g,tr("disconnect"),8,68,MUTED);
        text(g,tr("trip")+(data.getString("bmsTrip").isEmpty()?"none":data.getString("bmsTrip")),8,82,data.getString("bmsTrip").isEmpty()?OK:BAD);
        text(g,tr("balance_heat")+n(data.getDouble("balanceHeatJ"))+" J",8,96,FG);
        text(g,"Min/max SOC "+n(data.getDouble("soc")*100)+" / "+n(data.getDouble("maxSOC")*100)+" %",8,110,FG);
        if(installed){text(g,tr("conductance"),164,133,MUTED);text(g,tr("contactor"),8,202,MUTED);}
        else text(g,tr("requires"),8,155,MUTED);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff64747d);g.fill(x,y,x+W,y+H,0xff26333c);g.fill(x,y,x+W,y+22,0xff46545c);
        text(g,title.getString(),8,7,accent());text(g,!fresh()?tr("stale"):data.getString("state"),245,7,!fresh()||data.getBoolean("failed")?BAD:OK);
        try{switch(tab){case DESIGN->designView(g);case INSPECT->inspect(g);case LAYOUT->layoutView(g);case MATERIALS->materials(g);case METRICS->metrics(g);case BMS->bmsView(g);case CURVE->curveView(g);}}
        catch(IllegalArgumentException ex){text(g,ex.getMessage(),8,54,BAD);}
        if(!error.isEmpty()||!data.getString("fault").isEmpty())text(g,error.isEmpty()?data.getString("fault"):error,8,201,BAD);
        super.render(g,mx,my,partial);
    }
    void graphicalFixtureTab(int selected){if(!NativePreviewPolicy.clientSmokeEnabled())throw new IllegalStateException("fixture only");switchTab(Tab.values()[selected]);}
}
