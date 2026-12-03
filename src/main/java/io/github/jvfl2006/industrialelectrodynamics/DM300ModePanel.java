package io.github.jvfl2006.industrialelectrodynamics;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Compact dynamic mode list. The rotary switch chooses a family; this panel selects its members. */
final class DM300ModePanel extends AbstractWidget {
    private final Supplier<DM300Mode> current;private final Consumer<DM300Mode> choose;
    private DM300Mode hovered;
    DM300ModePanel(int x,int y,int w,int h,Supplier<DM300Mode> current,Consumer<DM300Mode> choose){
        super(x,y,w,h,Component.translatable("ied.dm300.panel.subfunctions"));this.current=current;this.choose=choose;
    }
    private int cols(){return getHeight()<135?2:1;}
    private int header(){return getHeight()<113?28:35;}
    private int rowHeight(){return getHeight()<113?11:13;}
    private int listTop(){return getY()+header()+13;}
    private int rows(DM300Selector.Position p){return (p.modes.length+cols()-1)/cols();}
    private int cellWidth(){return (getWidth()-4)/cols();}
    private DM300Mode hit(double x,double y){
        var p=DM300Selector.position(current.get());
        int dx=(int)Math.floor(x-getX()-2),dy=(int)Math.floor(y-listTop());
        if(dx<0||dy<0||dx>=cellWidth()*cols()||dy>=rows(p)*rowHeight())return null;
        int idx=(dy/rowHeight())*cols()+dx/cellWidth();return idx<p.modes.length?p.modes[idx]:null;
    }
    @Override public void onClick(double x,double y){var m=hit(x,y);if(m!=null)choose.accept(m);}
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(!isFocused())return false;
        int step=key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_LEFT?-1:key==GLFW.GLFW_KEY_DOWN||key==GLFW.GLFW_KEY_RIGHT||key==GLFW.GLFW_KEY_SPACE||key==GLFW.GLFW_KEY_ENTER?1:0;
        if(step==0)return false;var m=current.get();choose.accept(DM300Selector.position(m).next(m,step));return true;
    }
    private static void fit(GuiGraphics g,Component text,int x,int y,int max,int color){
        if(max<=0)return;var font=Minecraft.getInstance().font;
        float scale=Math.min(1f,max/(float)Math.max(1,font.width(text)));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(scale,scale,1);
        g.drawString(font,text,0,0,color,false);g.pose().popPose();
    }
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
        var font=Minecraft.getInstance().font;int x=getX(),y=getY(),w=getWidth(),h=getHeight(),head=header();
        var m=current.get();var group=DM300Selector.position(m);var hover=hit(mx,my);
        if(hover!=hovered){hovered=hover;setTooltip(hover==null?null:Tooltip.create(Component.translatable(DM300ModeInfo.helpKey(hover))));}
        g.fill(x,y,x+w,y+head,0xffb8d1a2);
        fit(g,Component.translatable(group.titleKey()),x+5,y+4,w-10,0xff334632);
        fit(g,Component.translatable(DM300ModeInfo.titleKey(m)),x+5,y+15,w-10,0xff1e3526);
        String index=(group.index(m)+1)+" / "+group.modes.length;
        if(head>=35)g.drawString(font,index,x+w-font.width(index)-5,y+25,0xff3b5036,false);
        fit(g,Component.translatable("ied.dm300.panel.subfunctions"),x+2,y+head+2,w-4,0xffa6b3b8);
        int cw=cellWidth();
        for(int i=0;i<group.modes.length;i++){
            var mode=group.modes[i];int bx=x+2+(i%cols())*cw,by=listTop()+(i/cols())*rowHeight();
            boolean active=mode==m;
            g.fill(bx,by,bx+cw-2,by+rowHeight()-1,active?0xff58491f:mode==hover?0xff414d53:0xff30393e);
            if(active)g.fill(bx,by,bx+2,by+rowHeight()-1,0xffe9bc53);
            int color=!mode.supported()?0xfff1ac6c:active?0xffffd775:0xffe0e6e8;
            fit(g,Component.translatable(DM300ModeInfo.titleKey(mode)),bx+5,by+2,cw-17,color);
            if(active)g.fill(bx+cw-10,by+4,bx+cw-6,by+8,0xfff3cc61);
            else if(!mode.supported())g.drawString(font,"!",bx+cw-10,by+2,color,false);
        }
        int iy=listTop()+rows(group)*rowHeight()+3;
        var connection=DM300ModeInfo.connection(m);
        int color=switch(connection){case CLAMP->0xffedc762;case PROBES,SERIES->0xfff39893;case BOTH->0xff8bd5c4;default->0xffc4cbd0;};
        var label=Component.translatable(m.supported()?connection.key:"ied.dm300.dial.unavailable");
        String rating=DM300ModeInfo.rating(m);
        int rw=rating.isEmpty()?0:font.width(rating)+5;
        if(iy+9<=y+h){
            fit(g,label,x+2,iy,w-rw-5,m.supported()?color:0xfff1ac6c);
            if(!rating.isEmpty())g.drawString(font,rating,x+w-rw+2,iy,0xffcad5d9,false);
            iy+=12;
        }
        if(iy+9<=y+h){
            var lines=font.split(Component.translatable(DM300ModeInfo.helpKey(m)),Math.max(20,w-4));
            int visible=Math.max(0,(y+h-iy)/10);
            for(int j=0;j<Math.min(visible,lines.size());j++){
                if(j==visible-1&&lines.size()>visible){
                    String more="…";g.drawString(font,more,x+w-8,iy,0xffb4c0c5,false);
                    g.enableScissor(x+2,iy,x+w-10,iy+10);
                    g.drawString(font,lines.get(j),x+2,iy,0xffb4c0c5,false);g.disableScissor();
                }else g.drawString(font,lines.get(j),x+2,iy,0xffb4c0c5,false);
                iy+=10;
            }
        }
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput out){defaultButtonNarrationText(out);}
}
