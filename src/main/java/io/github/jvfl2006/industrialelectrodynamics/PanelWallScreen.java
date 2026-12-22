package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Overview of currently editable, connected game blocks on a common plane. */
final class PanelWallScreen extends Screen {
    private final PanelWire.WallView view;
    private final BitSet available, selected=new BitSet(PanelWall.MAX);
    private int x,y,step;
    private int confirm;
    private Button edit,apply,labels;
    PanelWallScreen(PanelWire.WallView view){
        super(t("wall"));this.view=view;available=BitSet.valueOf(view.mask());
    }
    static Component t(String key){return Component.translatable("ied.mp."+key);}
    @Override protected void init(){
        step=Math.max(6, Math.min((width-40)/15,(height-94)/15));
        x=(width-step*15)/2;y=24;
        int by=y+step*15+5;
        addRenderableWidget(Button.builder(t("all"),b->{selected.or(available);confirm=0;refresh();}).bounds(width/2-117,by,55,16).build());
        addRenderableWidget(Button.builder(t("none"),b->{selected.clear();confirm=0;refresh();}).bounds(width/2-60,by,55,16).build());
        edit=addRenderableWidget(Button.builder(t("edit_cell"),b->{
            PanelWire.wallAction(view.token(),selected,null);onClose();
        }).bounds(width/2-3,by,60,16).build());
        apply=addRenderableWidget(Button.builder(t("batch"),b->{
            if(confirm!=1){confirm=1;refresh();return;}
            PanelLayout layout=PanelEditor.clipboard()==null?PanelLayout.compact():PanelEditor.clipboard();
            PanelWire.wallAction(view.token(),selected,layout);onClose();
        }).bounds(width/2+59,by,58,16).build());
        labels=addRenderableWidget(Button.builder(t("label_cells"),b->{
            if(confirm!=2){confirm=2;refresh();return;}
            PanelWire.wallLabels(view.token(),selected);onClose();
        }).bounds(width/2-117,by+18,234,16).build());
        refresh();
    }
    private void refresh(){
        edit.active=selected.cardinality()==1;apply.active=!selected.isEmpty();
        apply.setMessage(t(confirm==1?"confirm":"batch"));labels.active=!selected.isEmpty();labels.setMessage(t(confirm==2?"confirm_labels":"label_cells"));
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0&&mx>=x&&my>=y&&mx<x+step*15&&my<y+step*15){
            int i=(int)((my-y)/step)*15+(int)((mx-x)/step);
            if(available.get(i)){
                boolean old=selected.get(i);
                if(!hasShiftDown())selected.clear();
                selected.set(i,!old||!hasShiftDown());confirm=0;refresh();
            }
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);
        g.drawCenteredString(font,title,width/2,5,0xffe2ecee);
        g.drawCenteredString(font,Component.translatable("ied.mp.wall_count",selected.cardinality(),available.cardinality()),width/2,15,0xff92b9c6);
        for(int i=0;i<PanelWall.MAX;i++){
            int a=x+(i%15)*step,b=y+(i/15)*step;
            int color=!available.get(i)?0xff19252b:selected.get(i)?0xffaa8244:0xff45675e;
            g.fill(a+1,b+1,a+step-1,b+step-1,color);
            if(i==112)g.renderOutline(a,b,step,step,0xffdfe7e8);
        }
        super.render(g,mx,my,partial);
        int by=y+step*15+42;
        g.drawCenteredString(font,t(confirm==1?"batch_warning":confirm==2?"label_warning":"wall_help"),width/2,by,confirm!=0?0xffffbb77:0xffb7c6cc);
    }
    @Override public boolean isPauseScreen(){return false;}
}
