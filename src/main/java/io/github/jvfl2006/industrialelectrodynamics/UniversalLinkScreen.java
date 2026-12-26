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

/** Searchable two-column engineering handheld: live source telemetry/commands and named channels/devices. */
final class UniversalLinkScreen extends Screen {
    private record Row(String name,String metric,String quality,String unit,double value,boolean available,String block,String coords,String extra){
        String reading(){return available?String.format(Locale.ROOT,"%.4g %s",value,unit).trim():quality;}
    }

    private static final int RIGHT_READ=0, RIGHT_CTRL=1, RIGHT_DEV=2;

    private final InteractionHand hand;
    private final List<Row> metrics=new ArrayList<>(), commands=new ArrayList<>(),
                            channels=new ArrayList<>(), controls=new ArrayList<>(), devices=new ArrayList<>();
    private final List<Button> leftRows=new ArrayList<>(), rightRows=new ArrayList<>();
    private String source="",coords="",selected="",selectedKind="read",chosenMetric="",chosenCommand="",deleteConfirm="",updateConfirm="";
    private int mo,co,capacity=128,controlCapacity=128,deviceCapacity=128,refreshTicks,slot,rightTab=RIGHT_DEV;
    private EditBox name,paramBox,metricSearch,channelSearch;
    private Button assign,assignDev,addToDev,remove,slotButton,leftTabRead,leftTabCtrl,rightTabRead,rightTabCtrl,rightTabDev,testButton;
    private boolean viewer,sourceEditable,controlMode;

    private UniversalLinkScreen(InteractionHand hand,CompoundTag data){super(tr("title"));this.hand=hand;load(data);}
    private static Component tr(String key){return Component.translatable("ied.link."+key);}
    private static Component tr(String key,Object... args){return Component.translatable("ied.link."+key,args);}

    private static Row metricRow(CompoundTag t,String key){
        return new Row(t.getString(key),t.getString("metric"),t.getString("quality"),t.getString("unit"),
            t.getDouble("value"),t.getBoolean("available")&&Double.isFinite(t.getDouble("value")),t.getString("block"),t.getString("coords"),"");
    }

    private static Row commandRow(CompoundTag t){
        String cmd=t.getString("command");
        String spec=t.getString("paramSpec");
        return new Row(cmd,t.getString("raw"),spec.isEmpty()?"trigger":spec,"",0,true,"","",spec);
    }

    private static Row controlRow(CompoundTag t){
        String cmd=t.getString("command");
        String params=t.getString("params");
        boolean ok=t.getBoolean("available");
        String summary=params.isEmpty()?cmd:cmd+"("+params+")";
        return new Row(t.getString("name"),cmd,ok?summary:"OFFLINE","",0,ok,t.getString("block"),t.getString("coords"),params);
    }

    private static Row deviceRow(CompoundTag t){
        boolean ok=t.getBoolean("available");
        String block=t.getString("block");
        int count=Math.max(1,t.getInt("count"));
        int colon=block.indexOf(':');
        String shortBlock=colon>=0?block.substring(colon+1):block;
        String label=count>1?(count+"x "+shortBlock):shortBlock;
        return new Row(t.getString("name"),block,ok?label:"OFFLINE","",0,ok,block,t.getString("coords"),"");
    }

    private void load(CompoundTag data){
        if(data==null)return;
        channels.clear();controls.clear();devices.clear();metrics.clear();commands.clear();
        for(var raw:data.getList("channels",Tag.TAG_COMPOUND))if(raw instanceof CompoundTag r&&channels.size()<128)channels.add(metricRow(r,"name"));
        for(var raw:data.getList("controls",Tag.TAG_COMPOUND))if(raw instanceof CompoundTag r&&controls.size()<128)controls.add(controlRow(r));
        for(var raw:data.getList("devices",Tag.TAG_COMPOUND))if(raw instanceof CompoundTag r&&devices.size()<128)devices.add(deviceRow(r));
        for(var raw:data.getList("metrics",Tag.TAG_COMPOUND))if(raw instanceof CompoundTag r&&metrics.size()<256)metrics.add(metricRow(r,"metric"));
        for(var raw:data.getList("commands",Tag.TAG_COMPOUND))if(raw instanceof CompoundTag r&&commands.size()<64)commands.add(commandRow(r));

        String nextSource=data.getString("source"),nextCoords=data.getString("coords");
        if(!source.equals(nextSource)||!coords.equals(nextCoords)){
            chosenMetric="";chosenCommand="";updateConfirm="";
            if(metrics.isEmpty()&&!commands.isEmpty())controlMode=true;
            else if(!metrics.isEmpty()&&commands.isEmpty())controlMode=false;
        }
        source=nextSource;coords=nextCoords;
        selected=data.getString("selected");
        selectedKind=data.getString("selectedKind");
        sourceEditable=data.getBoolean("sourceEditable");
        capacity=Math.max(1,Math.min(128,data.getInt("capacity")));
        controlCapacity=Math.max(1,Math.min(128,data.contains("controlCapacity")?data.getInt("controlCapacity"):128));
        deviceCapacity=Math.max(1,Math.min(128,data.contains("deviceCapacity")?data.getInt("deviceCapacity"):128));
        slot=Math.max(0,Math.min(5,data.getInt("slot")));
        viewer=data.getBoolean("viewer");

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
    private int rows(){return Math.max(2,Math.min(6,(height-164)/20));}
    private int h(){return 164+20*rows();}
    private int x(){return (width-w())/2;}
    private int y(){return (height-h())/2;}
    private int cw(){return (w()-32)/2;}
    private int right(){return x()+20+cw();}
    private int rowY(){return y()+76;}

    private List<Row> filtered(List<Row> values,EditBox filter){
        String q=filter==null?"":filter.getValue().toLowerCase(Locale.ROOT).trim();
        return values.stream().filter(r->(r.name()+" "+r.metric()+" "+r.block()+" "+r.unit()+" "+r.quality()).toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    private void page(int side,int delta){
        if(side==0)mo=Math.max(0,mo+delta);else co=Math.max(0,co+delta);updateRows();
    }

    private List<Row> activeRightList(){
        return rightTab==RIGHT_DEV?devices:rightTab==RIGHT_CTRL?controls:channels;
    }

    private String activeRightKind(){
        return rightTab==RIGHT_DEV?UniversalLinkItem.KIND_DEVICE:rightTab==RIGHT_CTRL?UniversalLinkItem.KIND_CTRL:UniversalLinkItem.KIND_READ;
    }

    private void updateRows(){
        if(leftRows.isEmpty()||rightRows.isEmpty())return;
        List<Row> leftSource=controlMode?commands:metrics;
        List<Row> rightSource=activeRightList();
        var ms=filtered(leftSource,metricSearch);var cs=filtered(rightSource,channelSearch);
        mo=Math.min(mo,Math.max(0,ms.size()-rows()));co=Math.min(co,Math.max(0,cs.size()-rows()));
        String leftActive=controlMode?chosenCommand:chosenMetric;
        String rightActive=activeRightKind().equals(selectedKind)?selected:"";
        for(int i=0;i<rows();i++){
            configureRow(leftRows.get(i),ms,mo+i,leftActive,controlMode);
            configureRow(rightRows.get(i),cs,co+i,rightActive,rightTab!=RIGHT_READ);
        }

        if(leftTabRead!=null){
            leftTabRead.setMessage(Component.literal((controlMode?"":"* ")+tr("tab_read").getString()+" ("+metrics.size()+")"));
            leftTabCtrl.setMessage(Component.literal((controlMode?"* ":"")+tr("tab_ctrl").getString()+" ("+commands.size()+")"));
            rightTabDev.setMessage(Component.literal((rightTab==RIGHT_DEV?"* ":"")+tr("tab_dev").getString()+" "+devices.size()));
            rightTabRead.setMessage(Component.literal((rightTab==RIGHT_READ?"* ":"")+tr("tab_read").getString()+" "+channels.size()));
            rightTabCtrl.setMessage(Component.literal((rightTab==RIGHT_CTRL?"* ":"")+tr("tab_ctrl").getString()+" "+controls.size()));
        }

        if(paramBox!=null){
            paramBox.visible=controlMode;
            paramBox.active=!viewer&&controlMode;
        }
        if(testButton!=null){
            testButton.visible=controlMode;
            testButton.active=!viewer&&controlMode&&((sourceEditable&&!chosenCommand.isEmpty())||(!selected.isEmpty()&&"ctrl".equals(selectedKind)));
        }

        boolean validName=name!=null&&name.getValue().trim().matches("[A-Za-z0-9_.-]{1,32}");
        if(assignDev!=null){
            assignDev.active=!viewer&&sourceEditable&&validName;
        }
        if(addToDev!=null){
            addToDev.active=!viewer&&sourceEditable&&validName;
        }
        if(assign!=null){
            boolean validSource=controlMode
                ? (sourceEditable&&commands.stream().anyMatch(r->r.name().equals(chosenCommand)))
                : (sourceEditable&&metrics.stream().anyMatch(r->r.name().equals(chosenMetric)&&r.available()));
            assign.active=!viewer&&validName&&validSource;
            assign.setMessage(tr(updateConfirm.isEmpty()?"assign":"confirm_update"));
        }
        if(slotButton!=null){slotButton.setMessage(tr("slot",slot+1));slotButton.active=!viewer;}
        if(remove!=null){
            boolean hasRightSel=!rightActive.isEmpty();
            remove.active=!viewer&&hasRightSel;
            remove.setMessage(tr(deleteConfirm.equals(rightActive)&&hasRightSel?"confirm_delete":"remove"));
        }
    }

    private void configureRow(Button button,List<Row> list,int index,String active,boolean rawQuality){
        boolean visible=index<list.size();button.visible=visible;button.active=visible;
        button.setTooltip(null);
        if(visible){
            Row r=list.get(index);String marker=r.name().equals(active)?"* ":"";
            String detail=rawQuality?r.quality():r.reading();
            button.setTooltip(Tooltip.create(Component.literal(r.name()+" | "+detail+(r.coords().isEmpty()?"":"\n"+r.metric()+" | "+r.block()+" @ "+r.coords()))));
            String value=rawQuality?r.quality():r.reading();
            int room=Math.max(12,cw()-13-font.width(value)-font.width(marker));
            button.setMessage(Component.literal(marker+font.plainSubstrByWidth(r.name(),room)+" "+value));
        }
    }

    @Override protected void init(){
        String oldName=name==null?selected:name.getValue(), oldParam=paramBox==null?"":paramBox.getValue();
        String mf=metricSearch==null?"":metricSearch.getValue(), cf=channelSearch==null?"":channelSearch.getValue();
        leftRows.clear();rightRows.clear();
        int left=x()+12,right=right(),yy=y(),col=cw();

        int half=(col-2)/2;
        leftTabRead=addRenderableWidget(Button.builder(tr("tab_read"),b->{controlMode=false;updateConfirm="";mo=0;updateRows();}).bounds(left,yy+32,half,16).build());
        leftTabCtrl=addRenderableWidget(Button.builder(tr("tab_ctrl"),b->{controlMode=true;updateConfirm="";mo=0;updateRows();}).bounds(left+half+2,yy+32,half,16).build());

        int rThird=(col-4)/3;
        rightTabDev=addRenderableWidget(Button.builder(tr("tab_dev"),b->{rightTab=RIGHT_DEV;deleteConfirm="";co=0;updateRows();}).bounds(right,yy+32,rThird,16).build());
        rightTabRead=addRenderableWidget(Button.builder(tr("tab_read"),b->{rightTab=RIGHT_READ;deleteConfirm="";co=0;updateRows();}).bounds(right+rThird+2,yy+32,rThird,16).build());
        rightTabCtrl=addRenderableWidget(Button.builder(tr("tab_ctrl"),b->{rightTab=RIGHT_CTRL;deleteConfirm="";co=0;updateRows();}).bounds(right+2*(rThird+2),yy+32,col-2*(rThird+2),16).build());

        metricSearch=new EditBox(font,left,yy+52,col-44,18,tr("search"));metricSearch.setMaxLength(48);metricSearch.setHint(tr("search"));metricSearch.setValue(mf);addRenderableWidget(metricSearch);
        channelSearch=new EditBox(font,right,yy+52,col-44,18,tr("search"));channelSearch.setMaxLength(48);channelSearch.setHint(tr("search"));channelSearch.setValue(cf);addRenderableWidget(channelSearch);
        for(int side=0;side<2;side++){
            int s=side,l=side==0?left:right;
            addRenderableWidget(Button.builder(Component.literal("<"),b->page(s,-rows())).bounds(l+col-42,yy+52,20,18).build());
            addRenderableWidget(Button.builder(Component.literal(">"),b->page(s,rows())).bounds(l+col-21,yy+52,20,18).build());
        }
        for(int i=0;i<rows();i++){
            final int idx=i;
            leftRows.add(addRenderableWidget(Button.builder(Component.empty(),b->{
                var list=filtered(controlMode?commands:metrics,metricSearch);
                if(mo+idx<list.size()){
                    Row picked=list.get(mo+idx);
                    if(controlMode)chosenCommand=picked.name();else chosenMetric=picked.name();
                    updateConfirm="";updateRows();
                }
            }).bounds(left,rowY()+20*i,col,18).build()));
            rightRows.add(addRenderableWidget(Button.builder(Component.empty(),b->{
                var list=filtered(activeRightList(),channelSearch);
                if(co+idx<list.size()){
                    Row picked=list.get(co+idx);
                    String id=picked.name();
                    name.setValue(id);
                    if(rightTab==RIGHT_CTRL&&paramBox!=null)paramBox.setValue(picked.extra());
                    deleteConfirm="";
                    int act=rightTab==RIGHT_DEV?UniversalLinkNetwork.SELECT_DEV:rightTab==RIGHT_CTRL?UniversalLinkNetwork.SELECT_CTRL:UniversalLinkNetwork.SELECT;
                    UniversalLinkNetwork.request(hand,act,id,"");
                }
            }).bounds(right,rowY()+20*i,col,18).build()));
        }
        metricSearch.setResponder(v->{mo=0;updateRows();});channelSearch.setResponder(v->{co=0;updateRows();});

        int mid=rowY()+20*rows()+4;
        name=new EditBox(font,left,mid+12,col,18,tr("channel"));name.setMaxLength(32);name.setValue(oldName);name.setHint(tr("channel"));addRenderableWidget(name);
        name.setResponder(v->{updateConfirm="";updateRows();});

        paramBox=new EditBox(font,right,mid+12,col-52,18,tr("params"));paramBox.setMaxLength(64);paramBox.setValue(oldParam);paramBox.setHint(tr("params_hint"));
        addRenderableWidget(paramBox);
        testButton=addRenderableWidget(Button.builder(tr("test"),b->{
            String p=paramBox==null?"":paramBox.getValue().trim();
            UniversalLinkNetwork.request(hand,UniversalLinkNetwork.TEST_CTRL,selected,chosenCommand,p);
        }).bounds(right+col-50,mid+12,50,18).build());

        int buttonY=mid+34, sixth=(w()-34)/6;
        assignDev=addRenderableWidget(Button.builder(tr("save_device"),b->{
            String id=name.getValue().trim();
            if(!id.matches("[A-Za-z0-9_.-]{1,32}"))return;
            rightTab=RIGHT_DEV;updateConfirm="";deleteConfirm="";
            UniversalLinkNetwork.request(hand,UniversalLinkNetwork.ASSIGN_DEV,id,"","");
            updateRows();
        }).bounds(left,buttonY,sixth,20).build());

        addToDev=addRenderableWidget(Button.builder(tr("add_group"),b->{
            String id=name.getValue().trim();
            if(!id.matches("[A-Za-z0-9_.-]{1,32}"))return;
            rightTab=RIGHT_DEV;updateConfirm="";deleteConfirm="";
            UniversalLinkNetwork.request(hand,UniversalLinkNetwork.ADD_TO_DEV,id,"","");
            updateRows();
        }).bounds(left+sixth+2,buttonY,sixth,20).build());

        assign=addRenderableWidget(Button.builder(tr("assign"),b->{
            String id=name.getValue().trim();
            if(!id.matches("[A-Za-z0-9_.-]{1,32}"))return;
            if(controlMode){
                if(chosenCommand.isEmpty())return;
                if(controls.stream().anyMatch(r->r.name().equals(id))&&!id.equals(updateConfirm)){updateConfirm=id;updateRows();return;}
                rightTab=RIGHT_CTRL;updateConfirm="";deleteConfirm="";
                UniversalLinkNetwork.request(hand,UniversalLinkNetwork.ASSIGN_CTRL,id,chosenCommand,paramBox==null?"":paramBox.getValue().trim());
            }else{
                if(chosenMetric.isEmpty())return;
                if(channels.stream().anyMatch(r->r.name().equals(id))&&!id.equals(updateConfirm)){updateConfirm=id;updateRows();return;}
                rightTab=RIGHT_READ;updateConfirm="";deleteConfirm="";
                UniversalLinkNetwork.request(hand,UniversalLinkNetwork.ASSIGN,id,chosenMetric,"");
            }
            updateRows();
        }).bounds(left+2*(sixth+2),buttonY,sixth,20).build());

        remove=addRenderableWidget(Button.builder(tr("remove"),b->{
            if(selected.isEmpty())return;
            if(!selected.equals(deleteConfirm)){deleteConfirm=selected;updateRows();return;}
            deleteConfirm="";
            int act=rightTab==RIGHT_DEV?UniversalLinkNetwork.REMOVE_DEV:rightTab==RIGHT_CTRL?UniversalLinkNetwork.REMOVE_CTRL:UniversalLinkNetwork.REMOVE;
            UniversalLinkNetwork.request(hand,act,selected,"");
        }).bounds(left+3*(sixth+2),buttonY,sixth,20).build());

        addRenderableWidget(Button.builder(tr("refresh"),b->UniversalLinkNetwork.request(hand,UniversalLinkNetwork.REFRESH,"","")).bounds(left+4*(sixth+2),buttonY,sixth,20).build());
        slotButton=addRenderableWidget(Button.builder(tr("slot",slot+1),b->UniversalLinkNetwork.request(hand,UniversalLinkNetwork.SLOT,Integer.toString((slot+1)%6),"")).bounds(left+5*(sixth+2),buttonY,w()-24-5*(sixth+2),20).build());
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
        renderBackground(g);int left=x()+12,yy=y(),col=cw(),mid=rowY()+20*rows()+4;
        g.fill(x(),yy,x()+w(),yy+h(),0xff14212b);g.fill(x(),yy,x()+w(),yy+3,0xff39c4b2);
        g.drawString(font,title,left,yy+8,0xffe2eff4,false);
        String src=source.isEmpty()?tr("no_source").getString():source+" @ "+coords;
        g.drawString(font,font.plainSubstrByWidth(src,w()-24),left,yy+20,0xffaac7d1,false);
        String activePick=controlMode?chosenCommand:chosenMetric;
        String suffix="ctrl".equals(selectedKind)?" [CMD]":"dev".equals(selectedKind)?" [DEV]":"";
        String info=(controlMode?tr("command"):tr("metric")).getString()+": "+activePick+" | "+tr("selected").getString()+": "+selected+suffix;
        g.drawString(font,font.plainSubstrByWidth(info,w()-24),left,mid,0xff70d9c6,false);
        if(!source.isEmpty()&&((controlMode&&commands.isEmpty())||(!controlMode&&metrics.isEmpty()))){
            g.drawString(font,font.plainSubstrByWidth(tr(controlMode?"no_commands":"no_metrics").getString(),col),left,rowY()+4,0xff8fa3ad,false);
        }
        super.render(g,mouseX,mouseY,partial);
    }
}
