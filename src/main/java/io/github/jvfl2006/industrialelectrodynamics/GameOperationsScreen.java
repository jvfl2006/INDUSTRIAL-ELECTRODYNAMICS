package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

final class GameOperationsScreen extends Screen {
    private static final int W=316,H=228,ROWS=6;
    private final BlockPos pos;
    private final int accent;
    private CompoundTag data;
    private int x,y,page,ticks,sinceReply,filter;
    private Button prev,next,filterButton;
    private GameOperationsScreen(BlockPos pos,CompoundTag data){
        super(Component.translatable("block.industrialelectrodynamics."+data.getString("part")));
        this.pos=pos;this.data=data;accent=data.getString("part").startsWith("conversion")?0xff9eaaff:0xff9ab8c8;
    }
    static void receive(LabNetwork.Panel p){
        var mc=Minecraft.getInstance();
        if(p.open())mc.setScreen(new GameOperationsScreen(p.pos(),p.data()));
        else if(mc.screen instanceof GameOperationsScreen screen&&screen.pos.equals(p.pos())&&screen.data.getString("part").equals(p.data().getString("part"))){
            screen.data=p.data();screen.sinceReply=0;screen.refresh();
        }
    }
    boolean graphicalFixtureReady(String part){
        return NativePreviewPolicy.clientSmokeEnabled()&&part.equals(data.getString("part"))
            &&data.getBoolean("available")&&!data.getList("entries",10).isEmpty();
    }
    // Exercise the real screen button without changing any server/device state.
    void graphicalFixtureFilter(int target){
        if(!NativePreviewPolicy.clientSmokeEnabled()||target<0||target>2||filterButton==null)
            throw new IllegalStateException("Invalid graphical filter fixture");
        for(int i=0;i<3&&filter!=target;i++)filterButton.onPress();
        var observed=observedRows();int expected=0;
        for(int i=0;i<observed.size();i++){
            String status=observed.getCompound(i).getString("status");
            if(target==0||target==1&&java.util.Set.of("incomplete","pending").contains(status)
                ||target==2&&java.util.Set.of("fault","failed","suspended").contains(status))expected++;
        }
        if(filter!=target||visibleRows().size()!=expected||page!=0||!filterButton.getMessage().equals(filterLabel()))
            throw new IllegalStateException("Operations filter result or pagination mismatch");
    }
    private static net.minecraft.network.chat.MutableComponent tr(String k,Object... args){return Component.translatable("ied.ops."+k,args);}
    private boolean fresh(){return sinceReply<=100;}
    private net.minecraft.nbt.ListTag observedRows(){return fresh()?data.getList("entries",10):new net.minecraft.nbt.ListTag();}
    private net.minecraft.nbt.ListTag visibleRows(){
        var observed=observedRows();
        if(filter==0)return observed;
        var selected=new net.minecraft.nbt.ListTag();
        for(int i=0;i<observed.size();i++){
            var row=observed.getCompound(i);
            String status=row.getString("status");
            boolean match=filter==1?status.equals("incomplete")||status.equals("pending"):
                status.equals("fault")||status.equals("failed")||status.equals("suspended");
            if(match)selected.add(row);
        }
        return selected;
    }
    private Component filterLabel(){return tr(switch(filter){case 1->"filter_warning";case 2->"filter_fault";default->"filter_all";});}
    private int pages(){return Math.max(1,(visibleRows().size()+ROWS-1)/ROWS);}
    private void refresh(){
        page=Math.max(0,Math.min(page,pages()-1));
        if(prev!=null){prev.active=page>0;next.active=page+1<pages();}
        if(filterButton!=null)filterButton.setMessage(filterLabel());
    }
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;clearWidgets();
        prev=addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;refresh();}).bounds(x+12,y+199,24,19).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;refresh();}).bounds(x+42,y+199,24,19).build());
        filterButton=addRenderableWidget(Button.builder(filterLabel(),b->{filter=(filter+1)%3;page=0;refresh();}).bounds(x+150,y+199,76,19).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.ui.close"),b->onClose()).bounds(x+232,y+199,72,19).build());refresh();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        super.tick();sinceReply++;
        if(sinceReply==101)refresh();
        if(++ticks%40==0)LabNetwork.request(pos,false,new CompoundTag());
    }
    private void line(GuiGraphics g,String s,int a,int b,int max,int color){
        g.drawString(font,font.plainSubstrByWidth(s,max),x+a,y+b,color,false);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x-1,y-1,x+W+1,y+H+1,0xff89959b);
        g.fill(x,y,x+W,y+H,0xff263036);g.fill(x,y+23,x+W,y+25,accent);
        line(g,title.getString(),12,9,292,0xffeee7d5);
        line(g,tr("note",data.getInt("radius")).getString(),12,33,292,accent);
        var entries=visibleRows();
        if(fresh()&&data.getBoolean("available"))line(g,tr("coverage",data.getInt("count"),observedRows().size(),data.getInt("missingChunks")).getString(),12,48,292,data.getInt("missingChunks")>0?0xffe4c77d:0xffa5b7bb);
        if(!fresh())line(g,tr("stale").getString(),12,75,292,0xffffac80);
        else if(!data.getBoolean("available"))line(g,tr("unavailable").getString(),12,75,292,0xffffac80);
        else if(entries.isEmpty())line(g,tr(observedRows().isEmpty()?"none":"filter_none").getString(),12,75,292,0xffa5b7bb);
        for(int j=0;j<ROWS;j++){
            int index=page*ROWS+j;if(index>=entries.size())break;
            var e=entries.getCompound(index);int yy=63+j*21;
            g.fill(x+10,y+yy,x+306,y+yy+20,j%2==0?0xff34434a:0xff2b393f);
            var name=Component.translatable("block.industrialelectrodynamics."+e.getString("device"));
            String full=name.getString();String shown=font.width(full)>200?font.plainSubstrByWidth(full,200-font.width("…"))+"…":full;
            line(g,shown,14,yy+2,200,0xffeee7d5);
            line(g,e.getString("pos"),14,yy+11,200,0xff9badae);
            String status=e.getString("status");int color=switch(status){case "fault","failed","suspended"->0xffffa28c;case "incomplete","pending"->0xffe4c77d;case "active","closed"->0xffa5e3b2;default->0xffb7c2c5;};
            line(g,tr(status).getString(),220,yy+6,82,color);
        }
        line(g,tr("page",page+1,pages()).getString(),78,204,68,0xffd4dedb);
        super.render(g,mx,my,pt);
        int row=(my-y-63)/21,index=page*ROWS+row;
        if(mx>=x+10&&mx<=x+306&&my>=y+63&&my<y+63+ROWS*21&&(my-y-63)%21<20&&row>=0&&row<ROWS&&index<entries.size()){
            var e=entries.getCompound(index);
            // Keep complete localized readings accessible even when the table clips them.
            // No historical row is shown after the server reply becomes stale.
            g.renderComponentTooltip(font,java.util.List.of(
                Component.translatable("block.industrialelectrodynamics."+e.getString("device")),
                Component.literal(e.getString("pos")).withStyle(net.minecraft.ChatFormatting.GRAY),
                tr(e.getString("status")).withStyle(net.minecraft.ChatFormatting.AQUA)
            ),mx,my);
        }
    }
}
