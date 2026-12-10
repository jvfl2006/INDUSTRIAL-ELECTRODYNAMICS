package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Accessible full authored content, independent of inventory tooltip height. */
final class EquipmentGuideScreen extends Screen {
    private final Screen parent;
    private final String id;
    private final List<List<FormattedCharSequence>> pages=new ArrayList<>();
    private int page,x,y,w,h;
    private Button back,next;
    EquipmentGuideScreen(Screen parent,String id){super(Component.translatable("item.industrialelectrodynamics."+id));this.parent=parent;this.id=id;}
    private void add(Component content,int limit){
        var lines=font.split(content,Math.max(20,w-24));
        for(int i=0;i<lines.size();i+=limit)pages.add(List.copyOf(lines.subList(i,Math.min(i+limit,lines.size()))));
    }
    @Override protected void init(){
        w=Math.min(410,width-10);h=Math.min(282,height-10);x=(width-w)/2;y=(height-h)/2;
        pages.clear();int limit=Math.max(1,(h-66)/font.lineHeight);
        add(Component.translatable("ied.education.what").append("\n\n").append(Component.translatable("ied.catalog."+id+".description")),limit);
        String key=EducationGuide.key(id);
        if(key!=null)for(String field:EducationGuide.FIELDS)
            add(Component.translatable("ied.education."+field).append("\n\n").append(Component.translatable(key+field)),limit);
        var specs=new ArrayList<Component>();ItemCatalogTooltips.specifications(id,specs);
        var technical=Component.translatable("ied.education.specifications");
        for(var line:specs)technical.append("\n\n").append(line);
        technical.append("\n\n").append(Component.translatable("ied.catalog.game"));add(technical,limit);
        page=Math.max(0,Math.min(page,pages.size()-1));
        back=addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;refresh();}).bounds(x+8,y+h-26,28,20).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;refresh();}).bounds(x+w-36,y+h-26,28,20).build());
        refresh();
    }
    int pageCount(){return pages.size();}
    private void refresh(){back.active=page>0;next.active=page+1<pages.size();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        renderBackground(g);g.fill(x,y,x+w,y+h,0xff20282d);g.fill(x,y,x+w,y+3,0xffd4ba77);
        g.drawCenteredString(font,font.plainSubstrByWidth(title.getString(),w-20),x+w/2,y+12,0xfff1d28b);
        int yy=y+30;if(!pages.isEmpty())for(var line:pages.get(page)){g.drawString(font,line,x+12,yy,0xffe6ebee,false);yy+=font.lineHeight;}
        g.drawCenteredString(font,(page+1)+" / "+pages.size(),x+w/2,y+h-20,0xffd4ba77);
        super.render(g,mx,my,dt);
    }
}
