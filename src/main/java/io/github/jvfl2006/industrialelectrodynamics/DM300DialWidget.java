package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Click the detent ring, scroll, or use arrow keys. Enter cycles its submode. */
final class DM300DialWidget extends AbstractWidget {
    private final Supplier<DM300Mode> current;private final Consumer<DM300Mode> choose;
    private final int radius;
    private DM300Selector.Position cached,hovered;
    private List<int[]> highlight=List.of();
    DM300DialWidget(int x,int y,int diameter,Supplier<DM300Mode> current,Consumer<DM300Mode> choose){
        super(x,y,diameter,diameter,Component.translatable("ied.dm300.dial.title"));
        this.radius=diameter/2;this.current=current;this.choose=choose;
    }
    private int cx(){return getX()+radius;}private int cy(){return getY()+radius;}
    private int ring(){return Math.max(19,radius-22);}
    private int knob(){return Math.max(10,ring()-18);}
    private void step(int direction){choose.accept(DM300Selector.step(DM300Selector.position(current.get()),direction).modes[0]);}
    private void variant(){var m=current.get();choose.accept(DM300Selector.position(m).next(m,1));}
    @Override public void onClick(double x,double y){
        double dx=x-cx(),dy=y-cy(),d=Math.hypot(dx,dy);
        if(d<=knob()){variant();return;}
        if(d>radius+7)return;
        var target=DM300Selector.at(dx,dy);var m=current.get();
        if(target!=DM300Selector.position(m))choose.accept(target.modes[0]);
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(!isMouseOver(x,y)||delta==0)return false;step(delta>0?-1:1);return true;
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(!isFocused())return false;
        if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_UP){step(-1);return true;}
        if(key==GLFW.GLFW_KEY_RIGHT||key==GLFW.GLFW_KEY_DOWN){step(1);return true;}
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_SPACE){variant();return true;}
        return false;
    }
    private static void disc(GuiGraphics g,int x,int y,int r,int color){
        for(int dy=-r;dy<=r;dy++){int dx=(int)Math.sqrt(r*r-dy*dy);g.fill(x-dx,y+dy,x+dx+1,y+dy+1,color);}
    }
    /** Cache horizontal spans of the selected annular sector, rather than rasterizing every frame. */
    private List<int[]> sector(DM300Selector.Position p){
        if(cached==p)return highlight;
        int outer=ring(),inner=Math.max(knob()+3,outer-16);var spans=new ArrayList<int[]>();
        for(int dy=-outer;dy<=outer;dy++){
            int start=Integer.MIN_VALUE;
            for(int dx=-outer;dx<=outer+1;dx++){
                double d=dx*dx+dy*dy;
                boolean inside=dx<=outer&&d<=outer*outer&&d>=inner*inner&&DM300Selector.at(dx,dy)==p;
                if(inside&&start==Integer.MIN_VALUE)start=dx;
                if(!inside&&start!=Integer.MIN_VALUE){spans.add(new int[]{start,dy,dx});start=Integer.MIN_VALUE;}
            }
        }
        cached=p;highlight=List.copyOf(spans);return highlight;
    }
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
        var font=Minecraft.getInstance().font;int x=cx(),y=cy(),ring=ring(),knob=knob();
        var selected=DM300Selector.position(current.get());
        double distance=Math.hypot(mx-x,my-y);
        var hover=isHovered()&&distance>knob&&distance<=radius+7?DM300Selector.at(mx-x,my-y):null;
        if(hover!=hovered){hovered=hover;setTooltip(hover==null?null:Tooltip.create(Component.translatable(hover.titleKey())));}
        disc(g,x,y,ring+3,0xff13191c);disc(g,x,y,ring,0xff30383c);disc(g,x,y,ring-13,0xff20262a);
        for(var span:sector(selected))g.fill(x+span[0],y+span[1],x+span[2],y+span[1]+1,0xff866526);
        for(int i=0;i<DM300Selector.POSITIONS.length;i++){
            double a=(i+.5)*2*Math.PI/DM300Selector.POSITIONS.length;
            g.pose().pushPose();g.pose().translate(x,y,0);g.pose().mulPose(Axis.ZP.rotationDegrees((float)Math.toDegrees(a)));
            g.fill(0,-ring,1,-ring+9,0xff141a1d);g.pose().popPose();
        }
        // Fixed top index, distinct from the moving selector pointer.
        g.fill(x-2,y-ring-3,x+3,y-ring,0xffd2dadd);g.fill(x-1,y-ring,x+2,y-ring+2,0xffd2dadd);
        disc(g,x,y,knob+3,0xff59666c);disc(g,x,y,knob+1,0xff0e1417);disc(g,x,y,knob-1,0xff1b2226);
        for(var p:DM300Selector.POSITIONS){
            double a=DM300Selector.angle(p);int tx=x+(int)Math.round(Math.sin(a)*(ring+12)),ty=y-(int)Math.round(Math.cos(a)*(ring+12));
            int dotX=x+(int)Math.round(Math.sin(a)*(ring-7)),dotY=y-(int)Math.round(Math.cos(a)*(ring-7));
            boolean on=p==selected;int c=on?0xfff8d46e:p==hover?0xffffffff:0xffc0c9cd;
            g.fill(dotX-(on?2:1),dotY-(on?2:1),dotX+(on?3:2),dotY+(on?3:2),on?0xffffdc75:0xff78858b);
            float scale=Math.min(1f,Math.max(.65f,(radius-8)/65f));
            g.pose().pushPose();g.pose().translate(tx,ty,0);g.pose().scale(scale,scale,1);
            g.drawCenteredString(font,p.label,0,p.marking.isEmpty()?-4:-8,c);
            if(!p.marking.isEmpty()&&radius>=57){
                g.pose().scale(.78f,.78f,1);g.drawCenteredString(font,p.marking,0,2,on?0xffe9be56:0xff89979d);
            }
            g.pose().popPose();
        }
        g.pose().pushPose();g.pose().translate(x,y,0);
        g.pose().mulPose(Axis.ZP.rotationDegrees((float)Math.toDegrees(DM300Selector.angle(selected))));
        int grip=Math.max(4,knob/4);
        g.fill(-grip-1,-knob+4,grip+2,knob-4,0xff101518);
        g.fill(-grip,-knob+3,grip+1,knob-5,0xff4e5b60);
        g.fill(-grip+2,-knob+5,grip-1,knob-7,0xff717f84);
        g.fill(-2,-knob+3,3,-knob+10,0xfff5cf65);
        g.pose().popPose();
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput out){defaultButtonNarrationText(out);}
}
