package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.math.Axis;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Click the detent ring, scroll, or use arrow keys. Enter cycles its submode. */
final class DM300DialWidget extends AbstractWidget {
    private final Supplier<DM300Mode> current;private final Consumer<DM300Mode> choose;
    private final int radius;
    DM300DialWidget(int x,int y,int diameter,Supplier<DM300Mode> current,Consumer<DM300Mode> choose){
        super(x,y,diameter,diameter,Component.translatable("ied.dm300.dial.title"));
        this.radius=diameter/2;this.current=current;this.choose=choose;
    }
    private int cx(){return getX()+radius;}private int cy(){return getY()+radius;}
    private int ring(){return Math.max(24,radius-15);}
    private int knob(){return Math.max(15,ring()-18);}
    private void step(int direction){choose.accept(DM300Selector.step(DM300Selector.position(current.get()),direction).modes[0]);}
    private void variant(){var m=current.get();choose.accept(DM300Selector.position(m).next(m,1));}
    @Override public void onClick(double x,double y){
        double dx=x-cx(),dy=y-cy(),d=Math.hypot(dx,dy);
        if(d<=knob()){variant();return;}
        var target=DM300Selector.at(dx,dy);var m=current.get();
        choose.accept(target==DM300Selector.position(m)?target.next(m,1):target.modes[0]);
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
    @Override protected void renderWidget(GuiGraphics g,int mx,int my,float partial){
        var font=Minecraft.getInstance().font;int x=cx(),y=cy(),ring=ring(),knob=knob();
        var m=current.get();var selected=DM300Selector.position(m);
        disc(g,x,y,ring+3,0xff151a1d);disc(g,x,y,ring,0xff343d42);disc(g,x,y,ring-13,0xff20262a);
        disc(g,x,y,knob+3,isFocused()?0xffd8a72e:0xff6a757a);disc(g,x,y,knob,0xff11171a);
        for(var p:DM300Selector.POSITIONS){
            double a=DM300Selector.angle(p);int tx=x+(int)Math.round(Math.sin(a)*(ring+5)),ty=y-(int)Math.round(Math.cos(a)*(ring+5));
            int dotX=x+(int)Math.round(Math.sin(a)*(ring-10)),dotY=y-(int)Math.round(Math.cos(a)*(ring-10));
            boolean on=p==selected;int c=on?0xfff4cd63:0xffd2dadd;
            g.fill(dotX-1,dotY-1,dotX+2,dotY+2,on?0xfff4cd63:0xff77858b);
            g.drawCenteredString(font,p.label,tx,ty-4,c);
        }
        g.pose().pushPose();g.pose().translate(x,y,0);
        g.pose().mulPose(Axis.ZP.rotationDegrees((float)Math.toDegrees(DM300Selector.angle(selected))));
        int grip=Math.max(6,knob/4);
        g.fill(-grip,-knob+5,grip+1,knob-5,0xff515d62);
        g.fill(-grip+2,-knob+7,grip-1,knob-7,0xff69767b);
        g.fill(-2,-knob+5,3,-knob+13,0xfff5cf65);
        g.pose().popPose();
        if(isHovered())g.drawCenteredString(font,Component.translatable("ied.dm300.dial.select"),x,y+knob/2,0xfff2e5ba);
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput out){defaultButtonNarrationText(out);}
}
