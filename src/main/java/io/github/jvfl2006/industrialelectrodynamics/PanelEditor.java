package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static io.github.jvfl2006.industrialelectrodynamics.PanelLayout.*;

final class PanelEditor extends Screen {
    static PanelLayout clipboard;
    static PanelLayout clipboard(){
        if(clipboard==null)clipboard=PanelTemplates.load();
        return clipboard;
    }
    private final PanelWire.Address address;
    private final String linked, linkedKind;
    private PanelLayout draft,before;
    private final PanelLayout original;
    private final Deque<PanelLayout> past=new ArrayDeque<>();
    private int left,top,scale,side,index=-1,dx,dy;
    private boolean drag,resize,bad;
    private EditBox titleBox,deviceBox,label,channel,low,high;
    private Button sourceButton;
    private Source source=Source.LOCAL;
    private Kind addKind=Kind.DIAL;
    private String error="";
    private static Component tr(String key){return Component.translatable("ied.mp."+key);}
    PanelEditor(PanelWire.Open msg){
        super(tr("title"));address=msg.edit().target();linked=msg.selected();linkedKind=msg.selectedKind();draft=PanelLayout.decode(msg.edit().data());original=draft;
    }
    private Button button(int x,int y,int w,Component text,Runnable run){
        return addRenderableWidget(Button.builder(text,b->run.run()).bounds(x,y,w,16).build());
    }
    private EditBox box(int x,int y,int w,int length,String name){
        var b=addRenderableWidget(new EditBox(font,x,y,w,14,tr(name)));b.setMaxLength(length);return b;
    }
    @Override protected void init(){
        scale=Math.max(2,Math.min((width-154)/32,(height-56)/32));
        int size=32*scale;left=(width-size-144)/2;top=Math.max(22,(height-size)/2);side=left+size+8;
        int y=Math.max(3,(height-228)/2);
        titleBox=box(side,y+10,65,24,"title");
        deviceBox=box(side+68,y+10,66,32,"device");
        deviceBox.setHint(tr("device"));
        button(side,y+28,65,tr("bg"),()->set(new PanelLayout(draft.title(),(draft.background()+1)%COLORS.length,draft.device(),draft.widgets())));
        button(side+67,y+28,68,tr("undo"),()->{if(!past.isEmpty()){draft=past.removeLast();index=-1;fill();}});
        addRenderableWidget(Button.builder(tr("kind."+addKind.name()),b->{addKind=Kind.values()[(addKind.ordinal()+1)%Kind.values().length];b.setMessage(tr("kind."+addKind.name()));}).bounds(side,y+46,97,16).build());
        button(side+99,y+46,36,Component.literal("+"),this::add);
        label=box(side,y+74,134,24,"label");
        sourceButton=button(side,y+91,65,Component.literal("LOCAL"),()->{
            source=Source.values()[(source.ordinal()+1)%Source.values().length];channel.setValue("");sourceButton.setMessage(Component.literal(source.name()));
        });
        button(side+67,y+91,68,tr("link"),()->{
            if(linked.isEmpty()){error="no_link";return;}
            if(UniversalLinkItem.KIND_DEVICE.equals(linkedKind)){
                deviceBox.setValue(linked);
                if(index>=0){source=Source.DEVICE;sourceButton.setMessage(Component.literal("DEVICE"));}
            }else{
                source=Source.IED;sourceButton.setMessage(Component.literal("IED"));channel.setValue(linked);
            }
        });
        channel=box(side,y+110,134,64,"channel");
        low=box(side,y+138,65,24,"min");high=box(side+68,y+138,66,24,"max");
        button(side,y+155,65,tr("tint"),()->{
            if(index<0||!apply())return;
            Widget w=current();set(draft.replace(index,w.style((w.color()+1)%ACCENTS.length,w.label(),w.source(),w.channel(),w.low(),w.high())));
        });
        button(side+67,y+155,68,tr("apply"),this::apply);
        button(side,y+173,65,tr("copy"),()->{if(apply()){clipboard=draft.template();if(!PanelTemplates.save(clipboard))error="template_unsaved";}});
        button(side+67,y+173,68,tr("paste"),()->{if(clipboard()!=null){index=-1;set(clipboard.template());fill();}});
        button(side,y+191,65,tr("delete"),()->{if(index>=0){set(draft.replace(index,null));index=-1;fill();}});
        button(side+67,y+191,68,tr("save"),()->{if(apply()){PanelWire.submit(address,draft);onClose();}});
        fill();
    }
    private void set(PanelLayout next){
        if(!next.equals(draft)){if(past.size()>=32)past.removeFirst();past.addLast(draft);draft=next;}
        error="";
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(!(getFocused() instanceof EditBox)&&hasControlDown()&&key==80){
            index=-1;set(PanelLayout.compact());fill();return true;
        }
        if(!(getFocused() instanceof EditBox)&&hasControlDown()&&key==77){
            if(apply()){if(!draft.equals(original)){error="save_first";return true;}PanelWire.wall(address);onClose();}return true;
        }
        if(index>=0&&!(getFocused() instanceof EditBox)&&hasControlDown()&&key==82){
            if(apply())try{set(draft.replace(index,current().rotate()));}catch(IllegalArgumentException invalid){error="invalid";}
            return true;
        }
        if(index>=0&&!(getFocused() instanceof EditBox)&&hasControlDown()&&key==68){
            if(!apply())return true;
            Widget w=current();
            if(draft.widgets().size()<MAX)for(int y=4;y<=32-w.h();y++)for(int x=0;x<=32-w.w();x++){
                var n=w.copy(x,y);
                if(draft.widgets().stream().noneMatch(n::intersects)){
                    set(draft.replace(draft.widgets().size(),n));index=draft.widgets().size()-1;fill();return true;
                }
            }
            error="full";return true;
        }
        return super.keyPressed(key,scan,mods);
    }
    private Widget current(){return draft.widgets().get(index);}
    private void fill(){
        titleBox.setValue(draft.title());deviceBox.setValue(draft.device());Widget w=index<0?null:current();
        label.setValue(w==null?"":w.label());source=w==null?Source.LOCAL:w.source();
        channel.setValue(w==null?"":w.channel());sourceButton.setMessage(Component.literal(source.name()));
        low.setValue(w==null?"0":Double.toString(w.low()));high.setValue(w==null?"100":Double.toString(w.high()));
        error="";
    }
    private boolean apply(){
        try{
            PanelLayout next=new PanelLayout(titleBox.getValue(),draft.background(),deviceBox.getValue().trim(),draft.widgets());
            if(index>=0){
                Widget w=current();
                next=next.replace(index,w.style(w.color(),label.getValue(),source,channel.getValue().trim(),
                    Double.parseDouble(low.getValue()),Double.parseDouble(high.getValue())));
            }
            set(next);return true;
        }catch(IllegalArgumentException invalid){error="invalid";return false;}
    }
    private void add(){
        if(!apply())return;
        int w=switch(addKind){case DIAL,GRAPH,NUMBER,LABEL,SYMBOL->10;default->5;};
        int h=switch(addKind){case DIAL->9;case GRAPH,LEVER->6;default->4;};
        for(int y=4;y<=32-h;y++)for(int x=0;x<=32-w;x++){
            Widget n=piece(addKind,x,y,w,h,0,"");
            if(draft.widgets().size()<MAX&&draft.widgets().stream().noneMatch(n::intersects)){
                set(draft.replace(draft.widgets().size(),n));index=draft.widgets().size()-1;fill();return;
            }
        }
        error="full";
    }
    @Override public boolean mouseClicked(double mx,double my,int b){
        if(b==0&&mx>=left&&my>=top&&mx<left+32*scale&&my<top+32*scale){
            int x=(int)(mx-left)/scale,y=(int)(my-top)/scale;
            if(!apply())return true;
            setFocused(null);index=draft.hit(x,y);fill();bad=false;
            if(index>=0){
                var w=current();dx=x-w.x();dy=y-w.y();resize=dx>=w.w()-2&&dy>=w.h()-2;
                before=draft;drag=true;
            }
            return true;
        }
        return super.mouseClicked(mx,my,b);
    }
    @Override public boolean mouseDragged(double mx,double my,int b,double ax,double ay){
        if(!drag||b!=0)return super.mouseDragged(mx,my,b,ax,ay);
        int x=(int)Math.floor((mx-left)/scale),y=(int)Math.floor((my-top)/scale);
        Widget w=before.widgets().get(index);
        try{
            Widget n=resize?w.box(w.x(),w.y(),Math.max(4,x-w.x()+1),Math.max(3,y-w.y()+1)):w.box(x-dx,y-dy,w.w(),w.h());
            draft=before.replace(index,n);bad=false;
        }catch(IllegalArgumentException ex){bad=true;}
        return true;
    }
    @Override public boolean mouseReleased(double mx,double my,int b){
        if(!drag)return super.mouseReleased(mx,my,b);
        drag=false;PanelLayout end=draft;draft=before;if(!bad)set(end);bad=false;return true;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);
        g.fill(left-5,top-4,left+32*scale+4,top+32*scale+4,0xff111a20);
        var art=new PanelArt(){
            void rect(float x,float y,float w,float h,float z,int c){
                int a=left+Math.round(x*scale),b=top+Math.round(y*scale);
                g.fill(a,b,Math.max(a+1,left+Math.round((x+w)*scale)),Math.max(b+1,top+Math.round((y+h)*scale)),0xff000000|c);
            }
            void text(String s,float x,float y,float w,float h,float z,int c){
                if(s.isEmpty()||w<=0||h<=0)return;
                float k=Math.min(w*scale/Math.max(1,font.width(s)),h*scale/font.lineHeight);
                g.pose().pushPose();g.pose().translate(left+(x+w/2)*scale,top+(y+h/2)*scale,0);
                g.pose().scale(k,k,1);g.drawString(font,s,-font.width(s)/2,-4,c,false);g.pose().popPose();
            }
        };
        art.base(draft);
        for(int j=1;j<32;j++){
            int tint=j%4==0?0x3658cbd9:0x206a929f;
            g.fill(left+j*scale,top+4*scale,left+j*scale+1,top+32*scale,tint);
            if(j>=4)g.fill(left,top+j*scale,left+32*scale,top+j*scale+1,tint);
        }
        for(int i=0;i<draft.widgets().size();i++){
            var w=draft.widgets().get(i);
            float cx=left+(w.x()+w.w()/2f)*scale,cy=top+(w.y()+w.h()/2f)*scale;
            g.pose().pushPose();
            g.pose().translate(cx,cy,0);g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90*w.turn()));g.pose().translate(-cx,-cy,0);
            art.instrument(w,Double.NaN,Double.NaN,null,"--");g.pose().popPose();
            if(i==index){
                int x=left+w.x()*scale,y=top+w.y()*scale,a=w.w()*scale,b=w.h()*scale;
                int c=bad?0xffed614c:0xffffce70;
                g.renderOutline(x,y,a,b,c);g.fill(x+a-2*scale,y+b-2*scale,x+a,y+b,c);
            }
        }
        int y=Math.max(3,(height-228)/2);
        g.drawString(font,tr("title"),side,y,0xffdeedf1);
        g.drawString(font,tr("device"),side+68,y,0xff70d9c6);
        g.drawString(font,tr("label"),side,y+64,0xffdeedf1);
        g.drawString(font,tr("range"),side,y+128,0xffdeedf1);
        g.drawString(font,tr(error.isEmpty()?"help":error),left,top+32*scale+7,error.isEmpty()?0xffc2d7da:0xffff8066);
        g.drawString(font,tr("wall_shortcuts"),left,Math.min(height-10,top+32*scale+18),0xffacbac4);
        super.render(g,mx,my,partial);
    }
}
