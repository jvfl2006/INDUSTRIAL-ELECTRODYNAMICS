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

/** Engineering cutaway and live metering. Design reference inputs are client-only. */
public final class TransformerScreen extends Screen {
    private static final int W=316,H=228,INK=0xffe2d9c4,DIM=0xffa3b3b5,COPPER=0xffbf7844,BRONZE=0xffdbb663,GREEN=0xff9cdeb1;
    private static final int[] TAB_COLORS={0xffbf7844,0xff9cdeb1,0xffe8b16d,0xff88b9da};
    private CompoundTag data;private final BlockPos pos;private int x,y,tab,ticks;private boolean flux=true;
    private EditBox p,s,v,f;private Button apply;private String error="";
    private TransformerScreen(BlockPos pos,CompoundTag d){super(tr("title"));this.pos=pos;data=d;}
    static Component tr(String k){return Component.translatable("ied.tx."+k);}
    static void receive(LabNetwork.Panel m){
        var mc=Minecraft.getInstance();if(m.open())mc.setScreen(new TransformerScreen(m.pos(),m.data()));
        else if(mc.screen instanceof TransformerScreen t&&t.pos.equals(m.pos())){t.data=m.data();t.refreshControls();}
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){super.tick();if(++ticks%20==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;clearWidgets();
        String[] tabs={"construction","operation","diagnostic","help"};
        for(int j=0;j<4;j++){int k=j;addRenderableWidget(Button.builder(tr(tabs[j]),b->{tab=k;init();}).bounds(x+7+j*76,y+26,74,19).build()).active=j!=tab;}
        p=s=v=f=null;apply=null;
        if(tab==0){
            p=edit(12,145,64,data.getInt("p"));s=edit(86,145,64,data.getInt("s"));
            v=edit(169,145,63,24);f=edit(242,145,62,60);
            apply=addRenderableWidget(Button.builder(tr("apply"),b->apply()).bounds(x+12,y+199,138,20).build());
            addRenderableWidget(Button.builder(tr("flux"),b->flux=!flux).bounds(x+169,y+199,135,20).build());
        }else addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+238,y+200,66,19).build());
        refreshControls();
    }
    private void refreshControls(){if(apply==null)return;boolean edit=data.getBoolean("editable")&&!data.getBoolean("wired");apply.active=edit;p.setEditable(edit);s.setEditable(edit);}
    private EditBox edit(int a,int b,int w,double n){var e=new EditBox(font,x+a,y+b,w,18,Component.empty());e.setMaxLength(12);e.setValue(n==(int)n?Integer.toString((int)n):Double.toString(n));e.setTextColor(GREEN);addRenderableWidget(e);return e;}
    private static double val(EditBox e,double d){try{double v=Double.parseDouble(e.getValue().replace(',','.'));return Double.isFinite(v)?v:d;}catch(Exception ex){return d;}}
    private void apply(){
        double a=val(p,-1),b=val(s,-1);int max=data.getBoolean("modular")?200:800;
        if(a<10||b<10||a>max||b>max||a!=(int)a||b!=(int)b){error=tr("invalid").getString();return;}
        var t=new CompoundTag();t.putDouble("p",a);t.putDouble("s",b);LabNetwork.request(pos,true,t);error="";
    }
    private void draw(GuiGraphics g,String text,int a,int b,int color){g.drawString(font,text,x+a,y+b,color,false);}
    private void text(GuiGraphics g,String k,int a,int b,int color){draw(g,tr(k).getString(),a,b,color);}
    private void plate(GuiGraphics g,int a,int b,int w,int h,int bg){g.fill(x+a-1,y+b-1,x+a+w+1,y+b+h+1,0xff6a7476);g.fill(x+a,y+b,x+a+w,y+b+h,bg);g.fill(x+a,y+b,x+a+w,y+b+1,0xff9aa4a2);}
    private void wrap(GuiGraphics g,String k,int a,int b,int w,int c){int yy=b;for(var line:font.split(tr(k),w)){g.drawString(font,line,x+a,y+yy,c,false);yy+=11;}}
    private void coil(GuiGraphics g,int a,int b,int turns,int color){
        int n=Math.max(3,Math.min(16,turns/20));for(int j=0;j<n;j++){int yy=y+b+j*46/n;g.fill(x+a,yy,x+a+40,yy+Math.max(1,42/n),color);g.fill(x+a,yy,x+a+40,yy+1,0xfff1bf8a);}
    }
    private void diagram(GuiGraphics g,int np,int ns){
        plate(g,12,51,292,74,0xff10191d);
        for(int i=0;i<5;i++){
            int c=0xff49565c+i*0x00060707;
            g.fill(x+90+i*2,y+57+i*2,x+226-i*2,y+63+i*2,c);
            g.fill(x+90+i*2,y+115-i*2,x+226-i*2,y+121-i*2,c);
            g.fill(x+90+i*2,y+57,x+96+i*2,y+121,c);
            g.fill(x+220-i*2,y+57,x+226-i*2,y+121,c);
        }
        coil(g,80,66,np,COPPER);coil(g,196,66,ns,BRONZE);
        // The cutaway is a deliberately slowed visual illustration, not a scope trace.
        if(flux&&data.getBoolean("pmeasured")&&data.getDouble("pf")>.1&&data.getDouble("pv")>.05&&data.getDouble("energy")>1e-10){
            double hz=data.getDouble("pf"); // prefix p + f = measured frequency
            double phase=Math.sin(ticks*Math.min(.45,Math.max(.04,hz/300)));
            int t=(int)Math.round(48+42*phase);
            for(int j=0;j<3;j++){int k=Math.max(0,Math.min(96,t+(j-1)*7));g.fill(x+110+k,y+61,x+114+k,y+63,0xff6cb5e8);g.fill(x+206-k,y+116,x+210-k,y+118,0xff6cb5e8);}
        }
        draw(g,"P1",17,64,COPPER);draw(g,"P2",17,104,COPPER);draw(g,"S1",283,64,BRONZE);draw(g,"S2",283,104,BRONZE);
        draw(g,""+np+" T",126,74,COPPER);draw(g,""+ns+" T",168,96,BRONZE);
    }
    private String fmt(double n){return Double.isFinite(n)?String.format(Locale.ROOT,"%.3f",n):"--";}
    private String num(String side,String key,String unit){return !data.getBoolean("numericalSuspended")&&data.getBoolean(side+"measured")&&data.contains(side+key,99)?EngineeringDisplay.quantity(data.getDouble(side+key),unit):"-- "+unit;}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);plate(g,0,0,W,H,0xff293135);g.fill(x+2,y+2,x+W-2,y+23,0xff3b494e);
        for(int a:new int[]{4,W-7})for(int b:new int[]{4,H-7}){g.fill(x+a,y+b,x+a+3,y+b+3,0xffafaaa0);g.fill(x+a+1,y+b+1,x+a+2,y+b+2,0xff30393c);}
        text(g,"title",12,9,INK);String st=data.getBoolean("numericalSuspended")?"SOLVER SUSPENDED":tr(data.getBoolean("formed")?"formed":"unformed").getString();draw(g,st,W-12-font.width(st),9,data.getBoolean("formed")&&!data.getBoolean("numericalSuspended")?GREEN:0xffe8b16d);
        if(tab==0){
            int np=(int)Math.max(1,val(p,data.getInt("p"))),ns=(int)Math.max(1,val(s,data.getInt("s")));
            if(data.getBoolean("modular")){np*=Math.max(1,data.getInt("pc"));ns*=Math.max(1,data.getInt("sc"));}
            diagram(g,np,ns);
            text(g,"primary",12,132,DIM);text(g,"secondary",86,132,DIM);text(g,"refv",169,132,DIM);text(g,"reff",242,132,DIM);
            double vv=val(v,24),hz=val(f,60);double area=data.getDouble("area");double b=hz>0&&area>0?Math.abs(vv)/(4.44*hz*np*area):Double.NaN;
            draw(g,"Ns/Np "+fmt((double)ns/np)+"   Vs ideal "+fmt(vv*ns/np)+" V",12,169,INK);
            draw(g,"B peak "+fmt(b)+" T   Ae "+fmt(area*1e4)+" cm2",12,181,Double.isFinite(b)&&b>1.5?0xffee9b72:GREEN);
            if(data.getBoolean("wired"))text(g,"disconnect",169,187,0xffe8b16d);
            if(!error.isEmpty())draw(g,error,12,190,0xffffa37f);
        }else if(tab==1){
            for(int j=0;j<2;j++){
                String k=j==0?"p":"s";int a=12+j*150;plate(g,a,52,142,104,0xff101c1a);
                text(g,j==0?"input":"output",a+7,59,j==0?COPPER:BRONZE);
                draw(g,num(k,"v","V RMS"),a+7,76,GREEN);draw(g,num(k,"i","A RMS"),a+7,90,GREEN);
                draw(g,num(k,"p","W"),a+7,104,INK);draw(g,num(k,"s","VA"),a+7,118,INK);draw(g,"PF "+num(k,"pf",""),a+7,132,DIM);draw(g,num(k,"f","Hz"),a+7,144,DIM);
            }
            draw(g,"Lm "+fmt(data.getDouble("lm"))+" H   R1 "+fmt(data.getDouble("rp"))+" ohm",12,165,INK);
            draw(g,"R2 "+fmt(data.getDouble("rs"))+" ohm   Em "+fmt(data.getDouble("energy"))+" J",12,177,INK);
            text(g,"linear",12,190,DIM);
        }else if(tab==2){
            wrap(g,data.getBoolean("modular")?"assembly":"compact",12,56,292,INK);
            if(data.getBoolean("modular")){int yy=108;for(var l:font.split(Component.literal(data.getString("diagnosis")),292)){g.drawString(font,l,x+12,y+yy,data.getBoolean("formed")?GREEN:0xffe8b16d,false);yy+=10;}}
            wrap(g,"limitations",12,132,292,DIM);
        }else{
            wrap(g,"help1",12,56,292,INK);wrap(g,"help2",12,100,292,INK);wrap(g,"help3",12,144,292,INK);
        }
        super.render(g,mx,my,pt);
        for(int j=0;j<TAB_COLORS.length;j++){int left=x+7+j*76;g.fill(left,y+45,left+74,y+47,j==tab?TAB_COLORS[j]:0xff465358);}
    }
    void graphicalFixtureTab(int selected){if(!NativePreviewPolicy.clientSmokeEnabled())throw new IllegalStateException("fixture only");tab=selected;init();}
}
