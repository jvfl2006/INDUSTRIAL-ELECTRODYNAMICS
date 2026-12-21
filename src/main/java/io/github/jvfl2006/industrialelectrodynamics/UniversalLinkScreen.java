package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

/** Searchable two-column engineering handheld: live source readings and named channels. */
final class UniversalLinkScreen extends Screen {
    private record Row(String name,String metric,String quality,String unit,double value,boolean available,String block,String coords){
        String reading(){return available?String.format(Locale.ROOT,"%.4g %s",value,unit).trim():quality;}
    }
    private final InteractionHand hand;
    private final List<Row> metrics=new ArrayList<>(),channels=new ArrayList<>();
    private final List<Button> metricRows=new ArrayList<>(),channelRows=new ArrayList<>();
    private String source="",coords="",selected="",chosenMetric="",deleteConfirm="",updateConfirm="";
    private int mo,co,capacity=128,refreshTicks,slot;
    private EditBox name,metricSearch,channelSearch;
    private Button assign,remove,slotButton;
    private boolean viewer,sourceEditable;
    private UniversalLinkScreen(InteractionHand hand,CompoundTag data){super(tr("title"));this.hand=hand;load(data);}
    private static Component tr(String key){return Component.translatable("ied.link."+key);}
    private static Row row(CompoundTag t,String key){
        return new Row(t.getString(key),t.getString("metric"),t.getString("quality"),t.getString("unit"),
            t.getDouble("value"),t.getBoolean("available")&&Double.isFinite(t.getDouble("value")),t.getString("block"),t.getString("coords"));
    }
    private void load(CompoundTag data){
        if(data==null)return;
        channels.clear();metrics.clear();
        for(var raw:data.getList("channels",Tag.TAG_COMPOUND))if(raw instanceof CompoundTag r&&channels.size()<128)channels.add(row(r,"name"));
        for(var raw:data.getList("metrics",Tag.TAG_COMPOUND))if(raw instanceof CompoundTag r&&metrics.size()<256)metrics.add(row(r,"metric"));
        String nextSource=data.getString("source"),nextCoords=data.getString("coords");
        if(!source.equals(nextSource)||!coords.equals(nextCoords)){chosenMetric="";updateConfirm="";}
        source=nextSource;coords=nextCoords;selected=data.getString("selected");sourceEditable=data.getBoolean("sourceEditable");
        capacity=Math.max(1,Math.min(128,data.getInt("capacity")));slot=Math.max(0,Math.min(5,data.getInt("slot")));viewer=data.getBoolean("viewer");
        // Never substitute another metric after a refresh or a temporarily missing reading.
        if(metrics.stream().noneMatch(r->r.name().equals(chosenMetric)&&r.available()))updateConfirm="";
        if(!deleteConfirm.equals(selected))deleteConfirm="";
    }
    static void receive(UniversalLinkNetwork.Snapshot packet){
        var mc=Minecraft.getInstance();
        if(mc.player==null||!(mc.player.getItemInHand(packet.hand()).getItem() instanceof UniversalLinkItem))return;
        if(mc.screen instanceof UniversalLinkScreen screen&&screen.hand==packet.hand()){
            screen.load(packet.data());screen.updateRows();
        }else if(packet.open())mc.setScreen(new UniversalLinkScreen(packet.hand(),packet.data()));
    }
    private int w(){return Math.min(480,width-12);}
    private int rows(){return Math.max(2,Math.min(7,(height-126)/20));}
    private int h(){return 126+20*rows();}
    private int x(){return (width-w())/2;}
    private int y(){return (height-h())/2;}
    private int cw(){return (w()-32)/2;}
    private int right(){return x()+20+cw();}
    private int rowY(){return y()+58;}
    private List<Row> filtered(List<Row> values,EditBox filter){
        String q=filter==null?"":filter.getValue().toLowerCase(Locale.ROOT).trim();
        return values.stream().filter(r->(r.name()+" "+r.metric()+" "+r.block()+" "+r.unit()).toLowerCase(Locale.ROOT).contains(q)).toList();
    }
    private void page(int side,int delta){
        if(side==0)mo=Math.max(0,mo+delta);else co=Math.max(0,co+delta);updateRows();
    }
    private void updateRows(){
        if(metricRows.isEmpty()||channelRows.isEmpty())return;
        var ms=filtered(metrics,metricSearch);var cs=filtered(channels,channelSearch);
        mo=Math.min(mo,Math.max(0,ms.size()-rows()));co=Math.min(co,Math.max(0,cs.size()-rows()));
        for(int i=0;i<rows();i++){
            configureRow(metricRows.get(i),ms,mo+i,chosenMetric);
            configureRow(channelRows.get(i),cs,co+i,selected);
        }
        if(assign!=null){assign.active=!viewer&&sourceEditable&&name!=null&&name.getValue().trim().matches("[A-Za-z0-9_.-]{1,32}")&&metrics.stream().anyMatch(r->r.name().equals(chosenMetric)&&r.available());assign.setMessage(tr(updateConfirm.isEmpty()?"assign":"confirm_update"));}
        if(slotButton!=null){slotButton.setMessage(Component.translatable("ied.link.slot",slot+1));slotButton.active=!viewer;}
        if(remove!=null){remove.active=!viewer&&!selected.isEmpty();remove.setMessage(tr(deleteConfirm.equals(selected)&&!selected.isEmpty()?"confirm_delete":"remove"));}
    }
    private void configureRow(Button button,List<Row> list,int index,String active){
        boolean visible=index<list.size();button.visible=visible;button.active=visible;
        button.setTooltip(null);
        if(visible){Row r=list.get(index);String marker=r.name().equals(active)?"* ":"";
            button.setTooltip(Tooltip.create(Component.literal(r.name()+" | "+r.reading()+(r.coords().isEmpty()?"":"\n"+r.metric()+" | "+r.block()+" @ "+r.coords()))));
            String value=r.reading();int room=Math.max(12,cw()-13-font.width(value)-font.width(marker));
            button.setMessage(Component.literal(marker+font.plainSubstrByWidth(r.name(),room)+" "+value));
        }
    }
    @Override protected void init(){
        String oldName=name==null?selected:name.getValue(),mf=metricSearch==null?"":metricSearch.getValue(),cf=channelSearch==null?"":channelSearch.getValue();
        metricRows.clear();channelRows.clear();
        int left=x()+12,right=right(),yy=y(),col=cw();
        metricSearch=new EditBox(font,left,yy+34,col-44,18,tr("search"));metricSearch.setMaxLength(48);metricSearch.setHint(tr("search"));metricSearch.setValue(mf);addRenderableWidget(metricSearch);
        channelSearch=new EditBox(font,right,yy+34,col-44,18,tr("search"));channelSearch.setMaxLength(48);channelSearch.setHint(tr("search"));channelSearch.setValue(cf);addRenderableWidget(channelSearch);
        for(int side=0;side<2;side++){int s=side,l=side==0?left:right;addRenderableWidget(Button.builder(Component.literal("<"),b->page(s,-rows())).bounds(l+col-42,yy+34,20,18).build());addRenderableWidget(Button.builder(Component.literal(">"),b->page(s,rows())).bounds(l+col-21,yy+34,20,18).build());}
        for(int i=0;i<rows();i++){
            final int slot=i;
            metricRows.add(addRenderableWidget(Button.builder(Component.empty(),b->{var list=filtered(metrics,metricSearch);if(mo+slot<list.size()){chosenMetric=list.get(mo+slot).name();updateConfirm="";updateRows();}}).bounds(left,rowY()+20*i,col,18).build()));
            channelRows.add(addRenderableWidget(Button.builder(Component.empty(),b->{var list=filtered(channels,channelSearch);if(co+slot<list.size()){
                String id=list.get(co+slot).name();name.setValue(id);deleteConfirm="";UniversalLinkNetwork.request(hand,UniversalLinkNetwork.SELECT,id,"");
            }}).bounds(right,rowY()+20*i,col,18).build()));
        }
        metricSearch.setResponder(v->{mo=0;updateRows();});channelSearch.setResponder(v->{co=0;updateRows();});
        int mid=rowY()+20*rows()+4;
        name=new EditBox(font,left,mid+12,w()-24,18,tr("channel"));name.setMaxLength(32);name.setValue(oldName);name.setHint(tr("channel"));addRenderableWidget(name);name.setResponder(v->{updateConfirm="";updateRows();});
        int buttonY=mid+34, third=(w()-30)/4;
        assign=addRenderableWidget(Button.builder(tr("assign"),b->{String id=name.getValue().trim();if(id.matches("[A-Za-z0-9_.-]{1,32}")&&!chosenMetric.isEmpty()){
            if(channels.stream().anyMatch(r->r.name().equals(id))&&!id.equals(updateConfirm)){updateConfirm=id;updateRows();return;}
            updateConfirm="";deleteConfirm="";UniversalLinkNetwork.request(hand,UniversalLinkNetwork.ASSIGN,id,chosenMetric);updateRows();}}).bounds(left,buttonY,third,20).build());
        remove=addRenderableWidget(Button.builder(tr("remove"),b->{if(selected.isEmpty())return;if(!selected.equals(deleteConfirm)){deleteConfirm=selected;updateRows();return;}deleteConfirm="";UniversalLinkNetwork.request(hand,UniversalLinkNetwork.REMOVE,selected,"");}).bounds(left+third+2,buttonY,third,20).build());
        addRenderableWidget(Button.builder(tr("refresh"),b->UniversalLinkNetwork.request(hand,UniversalLinkNetwork.REFRESH,"","")).bounds(left+2*(third+2),buttonY,third,20).build());
        slotButton=addRenderableWidget(Button.builder(Component.translatable("ied.link.slot",slot+1),b->UniversalLinkNetwork.request(hand,UniversalLinkNetwork.SLOT,Integer.toString((slot+1)%6),"")).bounds(left+3*(third+2),buttonY,third,20).build());
        updateRows();
    }
    @Override public boolean mouseScrolled(double mx,double my,double delta){
        if(my>=rowY()&&my<=rowY()+20*rows()&&mx>=x()&&mx<x()+w()){page(mx<right()?0:1,delta>0?-1:1);return true;}
        return super.mouseScrolled(mx,my,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        super.tick();if(minecraft==null||minecraft.player==null||!(minecraft.player.getItemInHand(hand).getItem() instanceof UniversalLinkItem)){onClose();return;}
        if(++refreshTicks%60==0)UniversalLinkNetwork.request(hand,UniversalLinkNetwork.REFRESH,"","");
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g);int left=x()+12,yy=y(),right=right(),col=cw(),mid=rowY()+20*rows()+4;
        g.fill(x(),yy,x()+w(),yy+h(),0xff14212b);g.fill(x(),yy,x()+w(),yy+3,0xff39c4b2);
        g.drawString(font,title,left,yy+8,0xffe2eff4,false);
        String src=source.isEmpty()?tr("no_source").getString():source+" @ "+coords;
        g.drawString(font,font.plainSubstrByWidth(src,col),left,yy+21,0xffaac7d1,false);
        g.drawString(font,tr("channels").getString()+" "+channels.size()+"/"+capacity,right,yy+21,0xffaac7d1,false);
        String info=tr("metric").getString()+": "+chosenMetric+" | "+tr("selected").getString()+": "+selected;
        g.drawString(font,font.plainSubstrByWidth(info,w()-24),left,mid,0xff70d9c6,false);
        super.render(g,mouseX,mouseY,partial);
    }
}
