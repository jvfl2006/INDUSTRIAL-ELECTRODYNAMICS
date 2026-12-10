package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
final class EngineeringHandbookScreen extends Screen {
    static final int CHAPTERS=13;
    private final CreativeCatalog.Section section;
    private final List<List<FormattedCharSequence>> pages=new ArrayList<>();
    private int page,x,y,w,h;private Button back,next;
    static void open(CreativeCatalog.Section section){Minecraft.getInstance().setScreen(new EngineeringHandbookScreen(section));}
    private EngineeringHandbookScreen(CreativeCatalog.Section section){super(Component.translatable("item.industrialelectrodynamics.handbook_"+section.id));this.section=section;}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        w=Math.min(390,width-12);h=Math.min(270,height-12);x=(width-w)/2;y=(height-h)/2;
        pages.clear();int lineLimit=Math.max(1,(h-64)/font.lineHeight);
        for(int chapter=0;chapter<CHAPTERS;chapter++)
            addPage(Component.translatable("ied.handbook."+section.id+"."+chapter),lineLimit);
        for(String id:CreativeCatalog.items(section)){
            String key=EducationGuide.key(id);if(key==null||CreativeCatalog.retired(id))continue;
            var content=Component.translatable("ied.education.appendix",Component.translatable("item.industrialelectrodynamics."+id)).append("\n\n")
                .append(Component.translatable("ied.catalog."+id+".description")).append("\n");
            for(String field:EducationGuide.FIELDS)content.append("\n").append(Component.translatable("ied.education."+field)).append(": ").append(Component.translatable(key+field)).append("\n");
            addPage(content,lineLimit);
        }
        page=Math.max(0,Math.min(page,pages.size()-1));
        back=addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;refresh();}).bounds(x+10,y+h-27,42,20).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;refresh();}).bounds(x+w-52,y+h-27,42,20).build());
        refresh();
    }
    private void addPage(Component content,int lineLimit){
        var lines=font.split(content,Math.max(20,w-30));
        for(int i=0;i<lines.size();i+=lineLimit)pages.add(List.copyOf(lines.subList(i,Math.min(lines.size(),i+lineLimit))));
    }
    private void refresh(){back.active=page>0;next.active=page+1<pages.size();}
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        renderBackground(g);g.fill(x,y,x+w,y+h,0xff4b3826);g.fill(x+4,y+4,x+w-4,y+h-4,0xfff1e4bf);
        g.fill(x+8,y+8,x+w-8,y+11,0xff000000|section.color);
        g.drawCenteredString(font,title,x+w/2,y+15,0xff503721);
        int yy=y+33;
        if(!pages.isEmpty())for(var line:pages.get(page)){g.drawString(font,line,x+15,yy,0xff372a1c,false);yy+=font.lineHeight;}
        g.drawCenteredString(font,(page+1)+" / "+pages.size(),x+w/2,y+h-20,0xff503721);
        super.render(g,mx,my,delta);
    }
}
