package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingGeometry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;

/** Modular supervisor using the compact TX panel's visual vocabulary.
 * All engineering readings are server snapshots, never simulated in the UI. */
final class SupervisorScreen extends Screen {
    private static final int W=316,H=228,INK=0xffe2d9c4,DIM=0xffa3b3b5,COPPER=0xffbf7844,BRONZE=0xffdbb663,GREEN=0xff9cdeb1,WARN=0xffe8b16d;
    private static final int[] TAB_COLORS={0xffbf7844,0xff9cdeb1,0xffe8b16d,0xff88b9da,0xffbc9fff,0xffe3ac69,0xff9bd5de,0xfffc9690,0xff8fd6af,0xffb9d0d9};
    private final BlockPos pos;
    private CompoundTag data;
    private int x,y,tab=9,ticks,page,sinceReply;
    private boolean flux=true;
    private EditBox p,s,v,f;
    private Button apply,choose,prev,next,resetInsulation;
    private final EditBox[] windingFields=new EditBox[2];
    private final Button[] windingApply=new Button[2],windingInsulation=new Button[2],windingGauge=new Button[2];
    private final long[] windingPositions=new long[2];
    private final int[] windingSections=new int[2];
    private final int[] observedTurns=new int[]{-1,-1};
    private String error="";
    private String pDraft,sDraft,vDraft="24",fDraft="60";
    private SupervisorScreen(BlockPos p,CompoundTag d){
        super(Component.translatable("ied.tx.modular_console_title"));pos=p;data=d;
        pDraft=Integer.toString(d.getInt("p"));sDraft=Integer.toString(d.getInt("s"));
    }
    static void receive(LabNetwork.Panel m){
        var mc=Minecraft.getInstance();
        if(m.open())mc.setScreen(new SupervisorScreen(m.pos(),m.data()));
        else if(mc.screen instanceof SupervisorScreen sc&&sc.pos.equals(m.pos())){
            int oldP=sc.data.getInt("p"),oldS=sc.data.getInt("s");
            sc.data=m.data();sc.sinceReply=0;
            if(oldP!=sc.data.getInt("p")||oldS!=sc.data.getInt("s")){
                sc.pDraft=Integer.toString(sc.data.getInt("p"));sc.sDraft=Integer.toString(sc.data.getInt("s"));
                if(sc.p!=null)sc.p.setValue(sc.pDraft);if(sc.s!=null)sc.s.setValue(sc.sDraft);
            }
            sc.refresh();
        }
    }
    // Dev-only screenshot fixture; never available in production gameplay.
    boolean graphicalFixtureReady(){
        return NativePreviewPolicy.clientSmokeEnabled()&&data.getBoolean("monumentalConsole")&&data.getBoolean("formed")&&coils().size()==(data.getBoolean("experimentalConsole")?4:2);
    }
    boolean graphicalFixtureExperimental(){
        return graphicalFixtureReady()&&data.getBoolean("experimentalConsole")&&data.getInt("magneticCycles")==2
            &&data.getDouble("heatCapacity")>0&&data.getList("path",10).stream()
                .map(cell->(CompoundTag)cell).anyMatch(cell->cell.getFloat("fluxShare")>0&&cell.getFloat("fluxShare")<.99f);
    }
    boolean graphicalFixtureIndustrial(String family){
        return NativePreviewPolicy.clientSmokeEnabled()&&data.getString("assemblyFamily").equals(family)&&!data.getBoolean("formed")
            &&data.getString("diagnosisKey").equals(family.equals("INDUSTRIAL")?"industrial_requirements":"heavy_industrial_requirements");
    }
    void graphicalFixtureTab(int index){
        if(!(graphicalFixtureReady()||graphicalFixtureIndustrial("INDUSTRIAL")||graphicalFixtureIndustrial("HEAVY_INDUSTRIAL"))||index<0||index>=TAB_COLORS.length)throw new IllegalStateException("invalid graphical fixture tab");
        if(index==0&&graphicalFixtureExperimental())flux=true;
        saveDraft();tab=index;init();
    }
    /** Client-only regression: exercise the timeout on a real received panel.
     * No command is sent and no world or device state is changed. */
    void graphicalFixtureFreshness(){
        if(!NativePreviewPolicy.clientSmokeEnabled()||tab!=0||apply==null||choose==null||!fresh())
            throw new IllegalStateException("Invalid supervisor freshness fixture");
        int previous=sinceReply;
        boolean wasEditable=editable(),wasApply=apply.active,wasChoose=choose.active;
        try{
            sinceReply=100;refresh();
            if(!fresh())throw new IllegalStateException("Premature snapshot timeout");
            sinceReply=101;refresh();
            if(fresh()||editable()||apply.active||choose.active)
                throw new IllegalStateException("Stale supervisor controls were not disabled");
        }finally{sinceReply=previous;refresh();}
        if(editable()!=wasEditable||apply.active!=wasApply||choose.active!=wasChoose)
            throw new IllegalStateException("Supervisor controls failed to recover");
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(sinceReply<101&&++sinceReply==101)refresh();if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    private boolean fresh(){return sinceReply<=100;}
    private static Component tr(String k,Object... args){return Component.translatable("ied.tx."+k,args);}
    private static String msg(String k,Object... args){return tr(k,args).getString();}
    private void saveDraft(){if(p!=null){pDraft=p.getValue();sDraft=s.getValue();vDraft=v.getValue();fDraft=f.getValue();}}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;clearWidgets();p=s=v=f=null;apply=choose=prev=next=resetInsulation=null;
        java.util.Arrays.fill(windingFields,null);java.util.Arrays.fill(windingApply,null);java.util.Arrays.fill(windingInsulation,null);java.util.Arrays.fill(windingGauge,null);java.util.Arrays.fill(observedTurns,-1);
        String[] tabs={"structure","windings","diagnostic","help","magnetics","thermal","electrical","protection","energy","overview"};
        int group=tab/3;
        addRenderableWidget(Button.builder(Component.literal("<"),b->{saveDraft();tab=((group+3)%4)*3;init();}).bounds(x+7,y+26,20,19).build());
        addRenderableWidget(Button.builder(Component.literal(">"),b->{saveDraft();tab=((group+1)%4)*3;init();}).bounds(x+289,y+26,20,19).build());
        for(int j=group*3;j<Math.min(tabs.length,group*3+3);j++){int k=j;addRenderableWidget(Button.builder(tr(tabs[j]),b->{saveDraft();tab=k;init();}).bounds(x+29+(j%3)*86,y+26,84,19).build()).active=j!=tab;}
        if(tab==0){
            p=edit(12,145,64,pDraft);s=edit(86,145,64,sDraft);v=edit(169,145,63,vDraft);f=edit(242,145,62,fDraft);
            apply=addRenderableWidget(Button.builder(tr("apply"),b->apply()).bounds(x+12,y+199,91,20).build());
            choose=addRenderableWidget(Button.builder(tr("select_core"),b->select()).bounds(x+107,y+199,96,20).build());
            addRenderableWidget(Button.builder(tr("flux"),b->flux=!flux).bounds(x+207,y+199,97,20).build());
        }else{
            if(tab==1||tab==6){
                prev=addRenderableWidget(Button.builder(Component.literal("<"),b->{page=Math.max(0,page-1);error="";init();}).bounds(x+12,y+199,26,19).build());
                next=addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;error="";init();}).bounds(x+42,y+199,26,19).build());
            }
            if(tab==1)for(int j=0;j<2;j++){
                int slot=j;
                windingInsulation[j]=addRenderableWidget(Button.builder(Component.literal("--"),b->cycleInsulation(slot)).bounds(x+19+j*150,y+73,128,16).build());
                 windingFields[j]=edit(19+j*150,133,65,"");
                windingApply[j]=addRenderableWidget(Button.builder(tr("apply"),b->applyWinding(slot)).bounds(x+88+j*150,y+133,59,18).build());
                windingGauge[j]=addRenderableWidget(Button.builder(Component.literal("--"),b->cycleGauge(slot)).bounds(x+19+j*150,y+151,128,13).build());
            }
            if(tab==7)resetInsulation=addRenderableWidget(Button.builder(tr("reset_insulation"),b->{if(editable()&&data.getBoolean("insulationTripped")){var cmd=new CompoundTag();cmd.putBoolean("resetInsulation",true);LabNetwork.request(pos,true,cmd);}}).bounds(x+12,y+199,130,19).build());
            addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+238,y+199,66,19).build());
        }
        refresh();
    }
    private EditBox edit(int a,int b,int w,String n){var e=new EditBox(font,x+a,y+b,w,18,Component.empty());e.setMaxLength(12);e.setValue(n);e.setTextColor(GREEN);return addRenderableWidget(e);}
    private ListTag coils(){return data.getList("coils",10);}
    private String diagnosis(){
        return data.contains("diagnosisKey",8)?tr("diagnosis."+data.getString("diagnosisKey")).getString():data.getString("diagnosis");
    }
    private boolean editable(){return fresh()&&data.getBoolean("editable")&&!data.getBoolean("numericalSuspended")&&!data.getBoolean("wired")&&data.getDouble("energy")<=1e-4;}
    private void refresh(){
        boolean ok=editable();if(resetInsulation!=null)resetInsulation.active=ok&&data.getBoolean("insulationTripped");if(apply!=null){p.setEditable(ok);s.setEditable(ok);apply.active=ok;choose.active=ok&&!data.getList("choices",10).isEmpty();}
        int pages=Math.max(1,(coils().size()+1)/2);page=Math.min(page,pages-1);if(prev!=null){prev.active=page>0;next.active=page+1<pages;}
        for(int j=0;j<2;j++)if(windingFields[j]!=null){
            int index=page*2+j;boolean exists=index<coils().size();
            windingFields[j].visible=exists;windingApply[j].visible=exists;windingInsulation[j].visible=exists;windingGauge[j].visible=exists;
            if(!exists){observedTurns[j]=-1;continue;}
            var c=coils().getCompound(index);long pos=c.getLong("windingPos");int sections=c.getInt("sections"),turns=c.getInt("turns");
            if(windingPositions[j]!=pos||windingSections[j]!=sections||observedTurns[j]!=turns){
                windingPositions[j]=pos;windingSections[j]=sections;observedTurns[j]=turns;windingFields[j].setValue(Integer.toString(turns));
            }
            windingFields[j].setEditable(ok);windingApply[j].active=ok;windingInsulation[j].active=ok;windingGauge[j].active=ok&&c.getDouble("maxConductorMm2")>=10;
            windingGauge[j].setMessage(Component.literal(String.format(Locale.ROOT,"Cu %.0f / %.0f mm²",c.getDouble("conductorMm2"),c.getDouble("maxConductorMm2"))));
             var cls=windingClass(c);windingInsulation[j].setMessage(Component.literal(cls.label+" | "+EngineeringDisplay.quantity(cls.withstandPeak,"V")).withStyle(style->style.withColor(cls.color)));
        }
    }
    private static ElectricalClass windingClass(CompoundTag c){try{return ElectricalClass.valueOf(c.getString("insulationClass"));}catch(IllegalArgumentException e){return ElectricalClass.MV;}}
     private void cycleInsulation(int slot){
         int index=page*2+slot;if(!editable()||index>=coils().size())return;
         var c=coils().getCompound(index);var values=ElectricalClass.values();var next=values[(windingClass(c).ordinal()+1)%values.length];
         var cmd=new CompoundTag();cmd.putInt("windingIndex",index);cmd.putLong("windingPos",c.getLong("windingPos"));cmd.putInt("windingSections",c.getInt("sections"));cmd.putString("insulationClass",next.name());
         LabNetwork.request(pos,true,cmd);error="";
     }
     private void cycleGauge(int slot){
        int index=page*2+slot;if(!editable()||index>=coils().size())return;
        var c=coils().getCompound(index);double current=c.getDouble("conductorMm2"),max=c.getDouble("maxConductorMm2"),next=6;
        for(double gauge:new double[]{6,10,16,25,35,50,70,95,120,150,185,240,300,400,500,630,800,1000,1600,2500})
            if(gauge>current&&gauge<=max){next=gauge;break;}
        var cmd=new CompoundTag();cmd.putInt("windingIndex",index);cmd.putLong("windingPos",c.getLong("windingPos"));cmd.putInt("windingSections",c.getInt("sections"));cmd.putDouble("conductorMm2",next);
        LabNetwork.request(pos,true,cmd);error="";
     }
     private void applyWinding(int slot){
        int index=page*2+slot;if(!editable()||index>=coils().size())return;
        var c=coils().getCompound(index);
        double turns=val(windingFields[slot],-1);
        if(turns!=(int)turns||turns<10||turns>c.getInt("capacity")){
            error=tr("winding_invalid").getString();return;
        }
        var n=new CompoundTag();n.putInt("windingIndex",index);n.putLong("windingPos",windingPositions[slot]);n.putInt("windingSections",windingSections[slot]);n.putInt("windingTurns",(int)turns);
        LabNetwork.request(pos,true,n);error="";
    }
    private void select(){
        if(!editable())return;
        var choices=data.getList("choices",10);if(choices.isEmpty())return;int index=-1;
        if(data.contains("selected"))for(int i=0;i<choices.size();i++)if(choices.getCompound(i).getLong("root")==data.getLong("selected"))index=i;
        var n=new CompoundTag();n.putBoolean("select",true);if(index+1>=choices.size())n.putBoolean("auto",true);else n.putLong("root",choices.getCompound(index+1).getLong("root"));LabNetwork.request(pos,true,n);
    }
    private static double val(EditBox e,double d){try{double a=Double.parseDouble(e.getValue().replace(',','.'));return Double.isFinite(a)?a:d;}catch(Exception ex){return d;}}
    private int capacity(boolean secondary){int max=WindingGeometry.MAX_TURNS;var list=coils();for(int i=0;i<list.size();i++){var c=list.getCompound(i);if(c.getBoolean("secondary")==secondary)max=Math.min(max,c.getInt("capacity"));}return max;}
    private void apply(){
        if(!editable())return;
        double a=val(p,-1),b=val(s,-1);
        if(a<10||b<10||a>capacity(false)||b>capacity(true)||a!=(int)a||b!=(int)b){error=msg("group_invalid",capacity(false),capacity(true));return;}
        var n=new CompoundTag();n.putDouble("p",a);n.putDouble("s",b);LabNetwork.request(pos,true,n);error="";
    }
    private void draw(GuiGraphics g,String s,int a,int b,int c){g.drawString(font,s,x+a,y+b,c,false);}
    private void fit(GuiGraphics g,String s,int a,int b,int max,int c){
        if(font.width(s)>max)s=font.plainSubstrByWidth(s,Math.max(0,max-font.width("…")))+"…";
        draw(g,s,a,b,c);
    }
    private void text(GuiGraphics g,String k,int a,int b,int c){draw(g,tr(k).getString(),a,b,c);}
    private void plate(GuiGraphics g,int a,int b,int w,int h,int bg){g.fill(x+a-1,y+b-1,x+a+w+1,y+b+h+1,0xff6a7476);g.fill(x+a,y+b,x+a+w,y+b+h,bg);g.fill(x+a,y+b,x+a+w,y+b+1,0xff9aa4a2);}
    private int wrap(GuiGraphics g,String s,int a,int b,int w,int c){for(var line:font.split(Component.literal(s),w)){g.drawString(font,line,x+a,y+b,c,false);b+=11;}return b;}
    private int metric(GuiGraphics g,String key,String value,int row){
        fit(g,msg(key),16,row,144,DIM);fit(g,value,165,row,135,INK);return row+20;
    }
    private String fmt(double n){return Double.isFinite(n)?String.format(Locale.ROOT,"%.3f",n):"--";}
    private String num(CompoundTag c,String key,String unit){
        if(data.getBoolean("numericalSuspended")||!c.getBoolean("measured")||!c.contains(key,99))return "-- "+unit;
        return EngineeringDisplay.quantity(c.getDouble(key),unit);
    }
    private static int coord(CompoundTag c,int axis){return c.getInt(axis==0?"x":axis==1?"y":"z");}
    private void diagram(GuiGraphics g,int np,int ns){
        plate(g,12,51,292,74,0xff10191d);
        var path=data.getList("path",10);
        if(path.isEmpty()){draw(g,msg("no_path"),24,81,WARN);return;}
        int[] lo={0,0,0},hi={0,0,0};
        var reinforcements=data.getList("reinforcements",10);var extensions=data.getList("windingExtensions",10);
        for(var group:java.util.List.of(path,reinforcements,extensions))for(int i=0;i<group.size();i++)for(int a=0;a<3;a++){int q=coord(group.getCompound(i),a);lo[a]=Math.min(lo[a],q);hi[a]=Math.max(hi[a],q);}
        // Project onto the two widest coordinate axes; prefer vertical Y when possible.
        Integer[] axes={0,1,2};java.util.Arrays.sort(axes,(a,b)->Integer.compare(hi[b]-lo[b],hi[a]-lo[a]));
        int u=axes[0],w=axes[1];if(u==1){int a=u;u=w;w=a;}
        int du=hi[u]-lo[u]+1,dw=hi[w]-lo[w]+1;
        double scale=Math.min(144.0/du,58.0/dw);
        int size=Math.max(1,(int)Math.floor(scale));
        int ox=158-(int)(du*scale/2),oy=88-(int)(dw*scale/2);
        for(int i=0;i<reinforcements.size();i++){
            var cell=reinforcements.getCompound(i);int a=ox+(int)((coord(cell,u)-lo[u])*scale),b=oy+(int)((hi[w]-coord(cell,w))*scale);
            g.fill(x+a,y+b,x+a+size,y+b+size,cell.getInt("depth")>1?0xff526b78:0xff428990);
            if(size>=5)g.fill(x+a,y+b,x+a+size,y+b+1,0xff9adadd);
        }
        for(int i=0;i<extensions.size();i++){
            var cell=extensions.getCompound(i);int a=ox+(int)((coord(cell,u)-lo[u])*scale),b=oy+(int)((hi[w]-coord(cell,w))*scale);
            g.fill(x+a,y+b,x+a+size,y+b+size,cell.getInt("type")==1?COPPER:BRONZE);
            if(size>=5)g.fill(x+a,y+b,x+a+size,y+b+1,0xffefbd80);
        }
        boolean branched=data.contains("magneticCycles");
        boolean independent=data.getInt("magneticPathCount")>1&&!data.getBoolean("coupledModes");
        for(int i=0;i<path.size();i++){
            var cell=path.getCompound(i);int a=ox+(int)((coord(cell,u)-lo[u])*scale),b=oy+(int)((hi[w]-coord(cell,w))*scale);
            int type=cell.getInt("type"),color=type==1?COPPER:type==2?BRONZE:0xff607078;
            if(branched&&flux&&cell.contains("fluxShare")){
                int blue=(int)(255*cell.getFloat("fluxShare"));
                color=0xff200000|((0x30+blue/3)<<8)|blue;
            }
            g.fill(x+a,y+b,x+a+size,y+b+size,color);
            if(size>=5)g.fill(x+a,y+b,x+a+size,y+b+1,type==0?0xff8a999d:0xffefbd80);
            if(type!=0&&size>=7){int bands=Math.max(2,Math.min(size-1,(type==1?np:ns)/35));for(int k=1;k<bands;k++){int yy=b+k*size/bands;g.fill(x+a,y+yy,x+a+size,y+yy+1,0xff543a2a);}}
        }
        if(flux&&!branched&&!independent&&!data.getBoolean("numericalSuspended")&&Math.abs(data.getDouble("flux"))>1e-9&&data.getDouble("energy")>1e-10){
            int i=(ticks/3)%path.size();var c=path.getCompound(i);int a=ox+(int)((coord(c,u)-lo[u])*scale),b=oy+(int)((hi[w]-coord(c,w))*scale);
            g.fill(x+a+size/3,y+b+size/3,x+a+Math.max(size/3+1,2*size/3),y+b+Math.max(size/3+1,2*size/3),0xff6cb5e8);
        }
        draw(g,"P "+np+" T",19,60,COPPER);draw(g,"S "+ns+" T",19,74,BRONZE);
        fit(g,msg("cells_short",data.contains("volumeCells",99)?data.getInt("volumeCells"):path.size()+reinforcements.size()+extensions.size()),241,60,59,DIM);fit(g,msg("coils_short",coils().size()),241,74,59,DIM);
        draw(g,msg(flux&&branched?"relative_flux":"projection"),19,111,DIM);
        fit(g,msg("magnetic_cells_short",path.size()),241,88,59,DIM);
        if(!extensions.isEmpty())fit(g,msg("extension_cells_short",extensions.size()),241,102,59,COPPER);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);plate(g,0,0,W,H,0xff293135);g.fill(x+2,y+2,x+W-2,y+23,0xff3b494e);
        for(int a:new int[]{4,W-7})for(int b:new int[]{4,H-7}){g.fill(x+a,y+b,x+a+3,y+b+3,0xffafaaa0);g.fill(x+a+1,y+b+1,x+a+2,y+b+2,0xff30393c);}
        String stTitle=title.getString();
        if(!fresh()){
            draw(g,font.plainSubstrByWidth(stTitle,292),12,9,INK);
            // Draw controls first, then cover the old readings and fields.
            // Navigation remains available, while all server edits are disabled.
            super.render(g,mx,my,pt);
            g.fill(x+8,y+50,x+W-8,y+196,0xff293135);
            wrap(g,msg("stale"),16,72,284,WARN);
            return;
        }
        String st=data.getBoolean("numericalSuspended")?msg("suspended").toUpperCase(Locale.ROOT):msg(data.getBoolean("formed")?"formed":"unformed");
        draw(g,font.plainSubstrByWidth(stTitle,Math.max(30,W-32-font.width(st))),12,9,INK);
        draw(g,st,W-12-font.width(st),9,data.getBoolean("formed")&&!data.getBoolean("numericalSuspended")?GREEN:WARN);
        if(tab==0){
            int np=(int)Math.max(1,val(p,data.getInt("p"))),ns=(int)Math.max(1,val(s,data.getInt("s")));
            diagram(g,np,ns);
            text(g,"primary",12,132,DIM);text(g,"secondary",86,132,DIM);text(g,"refv",169,132,DIM);text(g,"reff",242,132,DIM);
            draw(g,tr("default_ratio").getString()+" "+fmt((double)ns/np)+" | "+EngineeringDisplay.quantity(val(v,24)*ns/np,"V"),12,169,INK);
            fit(g,msg("nearby_summary",data.getList("choices",10).size(),msg(data.contains("selected")?"pinned":"automatic"),data.contains("volumeCells",99)?data.getInt("volumeCells"):data.getInt("segments")),12,181,292,DIM);
            if(!error.isEmpty())fit(g,error,12,190,292,WARN);else if(data.getBoolean("numericalSuspended"))fit(g,diagnosis(),12,190,292,WARN);else if(data.getBoolean("wired"))draw(g,msg("disconnect"),12,190,WARN);else if(data.getDouble("energy")>1e-4)draw(g,msg("wait_edit"),12,190,WARN);
            else if(!data.getBoolean("formed")||data.getBoolean("numericalSuspended")||data.getBoolean("insulationTripped"))draw(g,font.plainSubstrByWidth(diagnosis(),292),12,190,WARN);
        }else if(tab==1||tab==6){
            var list=coils();
            for(int j=0;j<2;j++){
                int i=page*2+j,a=12+j*150;plate(g,a,52,142,104,0xff101c1a);
                if(i>=list.size()){draw(g,msg("no_winding"),a+7,59,DIM);continue;}
                var c=list.getCompound(i);int color=c.getBoolean("secondary")?BRONZE:COPPER;
                fit(g,"#"+(i+1)+" "+(c.getBoolean("secondary")?"S":"P")+" "+c.getInt("turns")+" T "+(c.getInt("sign")>0?"+":"-")+(data.getBoolean("coupledModes")?" | "+msg("mode_short",c.getInt("magneticModeCount")):data.getInt("magneticPathCount")>1?" | "+msg("path_short",c.getInt("magneticPath")+1):""),a+7,59,128,color);
                if(tab==1){
                    // Class button occupies this row.
                    fit(g,msg("sections_short",c.getInt("sections"))+" | "+msg("cells_short",c.getInt("windingCells")),a+7,90,128,INK);
                    fit(g,msg("capacity")+"  "+c.getInt("capacity")+" T",a+7,103,128,INK);
                    fit(g,msg(c.getBoolean("customTurns")?"winding_custom":"winding_default")+" | "+EngineeringDisplay.quantity(c.getDouble("copperResistance"),"Ω"),a+7,118,128,DIM);
                    continue;
                }
                draw(g,num(c,"vrms","V RMS"),a+7,76,GREEN);draw(g,num(c,"irms","A RMS"),a+7,90,GREEN);
                draw(g,num(c,"watts","W signed"),a+7,104,INK);draw(g,num(c,"va","VA"),a+7,118,INK);
                draw(g,"PF "+num(c,"pf",""),a+7,132,DIM);draw(g,num(c,"hz","Hz"),a+7,144,DIM);
            }
            fit(g,data.getBoolean("numericalSuspended")?msg("frozen_snapshot"):(data.getInt("magneticPathCount")>1?msg("multi_field_summary",data.getInt("magneticPathCount"),EngineeringDisplay.quantity(data.getDouble("energy"),"J")):msg("field_summary",String.format(Locale.ROOT,"%.6f",data.getDouble("flux")),EngineeringDisplay.quantity(data.getDouble("energy"),"J"))),12,165,292,INK);
            fit(g,tab==1?(error.isEmpty()?msg("winding_edit_note"):error):msg("signed_power"),12,178,292,error.isEmpty()?DIM:WARN);
            fit(g,msg("core_summary",msg(data.getBoolean("saturated")?"saturated":"unsaturated")),12,189,292,data.getBoolean("saturated")?WARN:DIM);
            draw(g,msg("page",page+1,Math.max(1,(list.size()+1)/2)),78,204,DIM);
        }else if(tab==2){
            int yy=wrap(g,diagnosis(),12,56,292,data.getBoolean("formed")&&!data.getBoolean("numericalSuspended")?GREEN:WARN);
            yy=wrap(g,msg("core_choices",data.getInt("segments"),data.getList("choices",10).size()),12,yy+6,292,INK);
            if(!data.getBoolean("formed")){
                var issues=data.getList("assemblyIssues",10);
                if(!issues.isEmpty()){
                    var issue=issues.getCompound(0);for(int i=0;i<issues.size();i++)if(issues.getCompound(i).getString("reason").equals("requirements")){issue=issues.getCompound(i);break;}
                    String reason=issue.getString("reason");
                    fit(g,msg("issue."+reason)+" @ "+issue.getString("pos"),12,yy+5,292,WARN);yy+=16;
                    if(reason.equals("requirements")){fit(g,msg("assembly_counts",issue.getInt("cells"),issue.getInt("needCells"),issue.getInt("groups"),issue.getInt("needGroups"),issue.getInt("packs"),issue.getInt("needPacks")),12,yy+3,292,INK);yy+=14;}
                }
            }
            boolean formed=data.getBoolean("formed");
            yy=wrap(g,msg("group_capacity",formed?Integer.toString(capacity(false)):"—",formed?Integer.toString(capacity(true)):"—"),12,yy+5,292,INK);
            yy=wrap(g,msg("wired_summary",msg(data.getBoolean("wired")?"yes":"no"),msg(data.getBoolean("saturated")?"saturated":"unsaturated")),12,yy+5,292,DIM);
            wrap(g,msg("virtual_model"),12,yy+8,292,DIM);
        }else if(tab>=4){
            int yy=56;
            if(tab==4&&data.getInt("magneticPathCount")>1){
                var paths=data.getList("magneticPaths",10);
                for(int j=0;j<paths.size();j++){
                    var path=paths.getCompound(j);
                    fit(g,msg("path_short",j+1)+" | "+EngineeringDisplay.quantity(path.getDouble("energy"),"J")+" | "+msg(path.getBoolean("saturated")?"saturated":"unsaturated"),12,yy,292,INK);
                    yy+=16;
                }
                fit(g,msg(data.getBoolean("coupledModes")?"coupled_mode_note":"independent_path_note"),12,yy+3,292,DIM);
            }else if(tab==4){
                yy=metric(g,"inductance",data.contains("inductance")?EngineeringDisplay.quantity(data.getDouble("inductance"),"H"):"—",yy);
                yy=metric(g,"knee",data.contains("knee")?EngineeringDisplay.quantity(data.getDouble("knee"),"V·s"):"—",yy);
                yy=metric(g,"lanes",data.contains("minimumLanes")?Integer.toString(data.getInt("minimumLanes")):"—",yy);
                yy=metric(g,"reinforcement_count",data.contains("reinforcementCount")?Integer.toString(data.getInt("reinforcementCount")):"—",yy);
                if(data.contains("magneticCycles")){
                    yy=metric(g,"magnetic_cycles",Integer.toString(data.getInt("magneticCycles")),yy);
                    metric(g,"equivalent_core_area",EngineeringDisplay.quantity(data.getDouble("fluxAreaLanes"),""),yy);
                }
            }else if(tab==5){
                yy=metric(g,"core_temperature",data.contains("temperature")?EngineeringDisplay.quantity(data.getDouble("temperature"),"°C"):"—",yy);
                yy=metric(g,"core_heat_capacity",data.contains("heatCapacity")?EngineeringDisplay.quantity(data.getDouble("heatCapacity"),"J/K"):"—",yy);
                yy=metric(g,"retained_heat",EngineeringDisplay.quantity(data.getDouble("retainedHeatJ"),"J"),yy);
                yy=metric(g,"released_heat",EngineeringDisplay.quantity(data.getDouble("releasedHeatJ"),"J"),yy);
                yy=metric(g,"thermal_services",Integer.toString(data.getInt("thermalServices")),yy);
                wrap(g,tr("thermal_model_note").getString(),16,yy+4,280,DIM);
            }else if(tab==7){
                yy=metric(g,"solver",tr(data.getBoolean("numericalSuspended")?"suspended":"available").getString(),yy);
                yy=metric(g,"core_state",tr(data.getBoolean("saturated")?"saturated":"unsaturated").getString(),yy);
                yy=metric(g,"insulation_limit",data.getDouble("insulationLimit")>0?EngineeringDisplay.quantity(data.getDouble("insulationLimit"),"V"):"--",yy);
                yy=metric(g,"insulation_peak",EngineeringDisplay.quantity(data.getDouble("insulationPeak"),"V"),yy);
                wrap(g,tr(data.getBoolean("insulationTripped")?"diagnosis.insulation_tripped":"insulation_note").getString(),12,yy+4,292,data.getBoolean("insulationTripped")?WARN:DIM);
            }else if(tab==8){
                yy=metric(g,"stored",EngineeringDisplay.quantity(data.getDouble("energy"),"J"),yy);
                yy=metric(g,"copper_loss",EngineeringDisplay.quantity(data.getDouble("copperLossJ"),"J"),yy);
                yy=metric(g,"magnetizing_loss",EngineeringDisplay.quantity(data.getDouble("magnetizingLossJ"),"J"),yy);
                metric(g,"structure_loss",EngineeringDisplay.quantity(data.getDouble("structureLossJ"),"J"),yy);
            }else{
                yy=metric(g,"structure",st,yy);
                yy=metric(g,"segments",Integer.toString(data.getInt("segments")),yy);
                yy=metric(g,"windings",Integer.toString(coils().size()),yy);
                yy=metric(g,"volume_cells",data.contains("volumeCells")?Integer.toString(data.getInt("volumeCells")):"--",yy);
                yy=metric(g,"support_cells",data.contains("supportCells")?Integer.toString(data.getInt("supportCells")):"--",yy);
                if(data.getBoolean("monumentalConsole"))wrap(g,tr(switch(data.getString("assemblyFamily")){case "INDUSTRIAL"->"industrial_note";case "HEAVY_INDUSTRIAL"->"heavy_industrial_note";default->data.getBoolean("experimentalConsole")?"experimental_note":"console_note";}).getString(),16,yy+4,280,DIM);
            }
        }else{
            int yy=wrap(g,msg("game_help_1"),12,56,292,INK);
            yy=wrap(g,msg("game_help_2"),12,yy+6,292,INK);
            yy=wrap(g,tr("pack_help").getString(),12,yy+6,292,INK);
            yy=wrap(g,msg("game_help_3"),12,yy+10,292,INK);
            wrap(g,msg("game_help_4"),12,yy+6,292,DIM);
        }
        super.render(g,mx,my,pt);
        // Persistent tab accents preserve the familiar industrial palette.
        for(int j=(tab/3)*3;j<Math.min(10,(tab/3)*3+3);j++){
            int left=x+29+(j%3)*86;
            g.fill(left,y+45,left+84,y+47,j==tab?TAB_COLORS[j]:0xff465358);
        }
    }
}
