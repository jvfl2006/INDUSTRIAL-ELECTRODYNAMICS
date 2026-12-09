package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.ArrayList;
import java.util.List;

/** Isolated CI contact sheets: real Minecraft item renderer, no mock images. */
final class LotEModelGalleryScreen extends Screen {
    private static final int COLS=6,ROWS=4,COUNT=COLS*ROWS;
    private record Page(CreativeCatalog.Section section,List<String> ids){}
    private final List<Page> pages=new ArrayList<>();
    private int page;
    LotEModelGalleryScreen(){
        super(Component.literal("IED model review"));
        if(!NativePreviewPolicy.clientSmokeEnabled())throw new IllegalStateException("fixture only");
        for(var section:CreativeCatalog.Section.values()){
            var ids=CreativeCatalog.items(section);
            for(int start=0;start<ids.size();start+=COUNT)
                pages.add(new Page(section,List.copyOf(ids.subList(start,Math.min(start+COUNT,ids.size())))));
        }
    }
    int pageCount(){return pages.size();}
    void select(int selected){if(selected<0||selected>=pages.size())throw new IllegalArgumentException("page");page=selected;}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xff19242b);
        var current=pages.get(page);
        String label=Component.translatable("itemGroup."+IndustrialElectrodynamics.MOD_ID+"."+current.section.id).getString();
        g.drawString(font,label+"  •  "+(page+1)+"/"+pages.size(),6,6,0xffe4eaf1,false);
        int cw=(width-12)/COLS,ch=(height-24)/ROWS;
        for(int j=0;j<current.ids.size();j++){
            String id=current.ids.get(j);
            var item=ForgeRegistries.ITEMS.getValue(new ResourceLocation(IndustrialElectrodynamics.MOD_ID,id));
            if(item==null)throw new IllegalStateException("unregistered gallery item "+id);
            var stack=new ItemStack(item);
            int left=6+(j%COLS)*cw,top=18+(j/COLS)*ch;
            g.fill(left,top,left+cw-2,top+ch-2,0xff2b3942);
            g.fill(left,top,left+cw-2,top+1,0xff000000|current.section.color);
            int icon=Math.max(16,Math.min(30,ch-22));
            g.pose().pushPose();
            g.pose().translate(left+(cw-icon)/2f,top+2,0);
            g.pose().scale(icon/16f,icon/16f,1);
            g.renderItem(stack,0,0);
            g.pose().popPose();
            var lines=font.split(stack.getHoverName(),cw-4);
            for(int k=0;k<Math.min(2,lines.size());k++)
                g.drawString(font,lines.get(k),left+2,top+icon+3+9*k,0xffdce8ed,false);
        }
    }
}
