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
    private final List<IndexEntry> index=new ArrayList<>();
    private record IndexEntry(Component name,int page){}
    private boolean indexing;private int indexPage;
    int indexCount(){return index.size();} int currentPage(){return page;}
    static void open(CreativeCatalog.Section section){Minecraft.getInstance().setScreen(new EngineeringHandbookScreen(section));}
    private EngineeringHandbookScreen(CreativeCatalog.Section section){super(Component.translatable("item.industrialelectrodynamics.handbook_"+section.id));this.section=section;}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        w=Math.min(390,width-12);h=Math.min(270,height-12);x=(width-w)/2;y=(height-h)/2;
        pages.clear();index.clear();int lineLimit=Math.max(1,(h-85)/font.lineHeight);
        for(int chapter=0;chapter<CHAPTERS;chapter++){
            var content=Component.translatable("ied.handbook."+section.id+"."+chapter);
            String heading=content.getString().split("\\n",2)[0];
            index.add(new IndexEntry(Component.literal((chapter+1)+". "+heading),pages.size()));addPage(content,lineLimit);
        }
        var appendix=new ArrayList<>(CreativeCatalog.items(section));if(section==CreativeCatalog.Section.INFRASTRUCTURE)appendix.addAll(CreativeCatalog.items(CreativeCatalog.Section.URBAN));
        for(String id:appendix){
            String key=EducationGuide.key(id);if(key==null||CreativeCatalog.retired(id))continue;
            var name=Component.translatable("item.industrialelectrodynamics."+id);index.add(new IndexEntry(name,pages.size()));
            var content=Component.translatable("ied.education.appendix",name).append("\n\n")
                .append(Component.translatable("ied.catalog."+id+".description")).append("\n");
            for(String field:EducationGuide.FIELDS)content.append("\n").append(Component.translatable("ied.education."+field)).append(": ").append(Component.translatable(key+field)).append("\n");
            var specs=new ArrayList<Component>();ItemCatalogTooltips.specifications(id,specs);
            if(!specs.isEmpty()){content.append("\n").append(Component.translatable("ied.education.specifications")).append("\n");for(var spec:specs)content.append(spec).append("\n");}
            addPage(content,lineLimit);
        }
        page=Math.max(0,Math.min(page,pages.size()-1));
        if(indexing){buildIndex();return;}
        back=addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;refresh();}).bounds(x+10,y+h-27,42,20).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;refresh();}).bounds(x+w-52,y+h-27,42,20).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.handbook.index"),b->{indexing=true;indexPage=0;clearWidgets();buildIndex();}).bounds(x+w/2-48,y+h-48,96,18).build());
        refresh();
    }
    private int indexRows(){return Math.max(1,(h-65)/22);}
    private void buildIndex(){
        int rows=indexRows();indexPage=Math.max(0,Math.min(indexPage,Math.max(0,(index.size()-1)/rows)));
        for(int i=indexPage*rows;i<Math.min(index.size(),(indexPage+1)*rows);i++){
            var e=index.get(i);int yy=y+32+(i-indexPage*rows)*22;
            addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(e.name().getString(),w-32)),b->{page=e.page();indexing=false;clearWidgets();init();}).bounds(x+12,yy,w-24,20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("<"),b->{indexPage--;clearWidgets();buildIndex();}).bounds(x+10,y+h-27,42,20).build()).active=indexPage>0;
        addRenderableWidget(Button.builder(Component.literal(">"),b->{indexPage++;clearWidgets();buildIndex();}).bounds(x+w-52,y+h-27,42,20).build()).active=(indexPage+1)*rows<index.size();
        addRenderableWidget(Button.builder(Component.translatable("ied.handbook.resume"),b->{indexing=false;clearWidgets();init();}).bounds(x+w/2-50,y+h-27,100,20).build());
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
        if(!indexing&&!pages.isEmpty())for(var line:pages.get(page)){g.drawString(font,line,x+15,yy,0xff372a1c,false);yy+=font.lineHeight;}
        if(!indexing)g.drawCenteredString(font,(page+1)+" / "+pages.size(),x+w/2,y+h-20,0xff503721);
        super.render(g,mx,my,delta);
    }
}
