package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
public final class IndustrialPartScreen extends Screen {
    private final String part;private int x,y;
    private IndustrialPartScreen(String part){super(Component.translatable("block.industrialelectrodynamics."+part));this.part=part;}
    static void receive(LabNetwork.Panel p){if(p.open())Minecraft.getInstance().setScreen(new IndustrialPartScreen(p.data().getString("part")));}
    @Override protected void init(){x=(width-292)/2;y=(height-170)/2;addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+210,y+140,70,20).build());}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x-2,y-2,x+294,y+172,0xff839092);g.fill(x,y,x+292,y+170,0xff273337);g.fill(x,y,x+292,y+25,0xff48565a);
        g.drawString(font,title,x+10,y+9,0xffede1c6,false);
        g.drawString(font,Component.translatable(part.startsWith("urban_")?"ied.part.urban_structural":MonumentalDecorBlock.supports(part)?"ied.part.decorative":"ied.part.component"),x+10,y+37,MonumentalDecorBlock.supports(part)?0xffc3a5ff:0xffdcae71,false);
        int yy=y+55;
        for(var line:font.split(Component.translatable("ied.part."+part),270)){g.drawString(font,line,x+11,yy,0xffdce4df,false);yy+=12;}
        super.render(g,mx,my,pt);
    }
}
