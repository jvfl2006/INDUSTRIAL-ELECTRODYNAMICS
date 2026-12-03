package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class DM300HelpScreen extends Screen {
    private final Screen parent;private int page,x,y,w,h,scroll,maxScroll;
    private static final String[] PAGES={"controls","voltage","current","passive","power","display","errors"};
    DM300HelpScreen(Screen parent){super(Component.translatable("ied.dm300.help.title"));this.parent=parent;}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
    @Override protected void init(){
        w=Math.min(360,width-12);h=Math.min(230,height-12);x=(width-w)/2;y=(height-h)/2;int bw=(w-32)/3;
        addRenderableWidget(Button.builder(Component.translatable("ied.dm300.help.prev"),b->{page=(page+PAGES.length-1)%PAGES.length;scroll=0;}).bounds(x+8,y+h-26,bw,18).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.dm300.help.next"),b->{page=(page+1)%PAGES.length;scroll=0;}).bounds(x+12+bw,y+h-26,bw,18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->onClose()).bounds(x+16+2*bw,y+h-26,bw,18).build());
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){scroll=Math.max(0,Math.min(maxScroll,scroll-(int)Math.signum(delta)*3));return true;}
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(DM300Keys.HELP.matches(key,scan)){onClose();return true;}
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN){scroll=Math.min(maxScroll,scroll+1);return true;}
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_UP){scroll=Math.max(0,scroll-1);return true;}
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x,y,x+w,y+h,0xffd6a52d);g.fill(x+3,y+3,x+w-3,y+h-3,0xff252c31);
        g.drawString(font,title,x+10,y+10,0xfff0d179,false);
        String number=(page+1)+"/"+PAGES.length;g.drawString(font,number,x+w-10-font.width(number),y+10,0xffd1d9dd,false);
        g.fill(x+8,y+26,x+w-8,y+27,0xff68757b);
        var k="ied.dm300.help."+PAGES[page];g.drawString(font,Component.translatable(k+".title"),x+10,y+34,0xff8adab6,false);
        var lines=font.split(Component.translatable(k+".body"),w-25);int visible=Math.max(1,(h-86)/11);maxScroll=Math.max(0,lines.size()-visible);scroll=Math.min(scroll,maxScroll);
        int lineY=y+50;
        for(int j=scroll;j<Math.min(lines.size(),scroll+visible);j++){g.drawString(font,lines.get(j),x+10,lineY,0xffe1e9e9,false);lineY+=11;}
        if(maxScroll>0){int top=y+50,barHeight=visible*11;g.fill(x+w-9,top,x+w-6,top+barHeight,0xff4a555b);int size=Math.max(6,barHeight*visible/lines.size());int start=top+(barHeight-size)*scroll/maxScroll;g.fill(x+w-9,start,x+w-6,start+size,0xffe6c56a);}
        super.render(g,mx,my,pt);
    }
}
