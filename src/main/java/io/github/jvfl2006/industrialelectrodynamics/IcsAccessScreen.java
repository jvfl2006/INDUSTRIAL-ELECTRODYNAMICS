package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsAccessList;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** In-world per-instrument owner/engineer/operator/viewer management. */
final class IcsAccessScreen extends Screen {
    private final BlockPos pos;
    private CompoundTag data;
    private EditBox user;
    private Button role,grant,revoke,claim;
    private IcsAccessList.Role targetRole=IcsAccessList.Role.VIEWER;
    private int x,y,age,ticks;
    private static final int W=388,H=296;

    IcsAccessScreen(BlockPos pos,CompoundTag data){
        super(Component.translatable("ied.ics.access_title"));
        this.pos=pos;this.data=data;
    }
    static void receive(LabNetwork.Panel packet){
        var mc=Minecraft.getInstance();
        if(!(mc.screen instanceof IcsAccessScreen screen)
                ||!screen.pos.equals(packet.pos())||packet.data()==null
                ||!packet.data().hasUUID("token")||!screen.data.hasUUID("token")
                ||!screen.data.getUUID("token").equals(packet.data().getUUID("token")))return;
        screen.data=packet.data();screen.age=0;screen.refresh();
    }
    private static Component tr(String id){return Component.translatable("ied.ics."+id);}
    private boolean canManage(){return age<=100&&data.getBoolean("icsAccessManage");}
    @Override protected void init(){
        x=(width-W)/2;y=(height-H)/2;
        clearWidgets();
        user=new EditBox(font,x+16,y+205,210,18,tr("access_user"));
        user.setMaxLength(36);
        addRenderableWidget(user);
        role=addRenderableWidget(Button.builder(roleText(),b->{
            var roles=IcsAccessList.Role.values();
            targetRole=roles[(targetRole.ordinal()+1)%roles.length];
            b.setMessage(roleText());
        }).bounds(x+232,y+205,139,18).build());
        grant=addRenderableWidget(Button.builder(tr("access_grant"),b->apply("aclGrant"))
                .bounds(x+16,y+233,105,19).build());
        revoke=addRenderableWidget(Button.builder(tr("access_revoke"),b->apply("aclRevoke"))
                .bounds(x+127,y+233,105,19).build());
        claim=addRenderableWidget(Button.builder(tr("access_claim"),b->apply("aclClaim"))
                .bounds(x+238,y+233,133,19).build());
        addRenderableWidget(Button.builder(tr("overview_tab"),b->{
            Screen next="matrix".equals(data.getString("device"))
                    ?new IcsMatrixScreen(pos,data):new IcsPanelScreen(pos,data);
            Minecraft.getInstance().setScreen(next);
        }).bounds(x+238,y+266,133,19).build());
        refresh();
    }
    private Component roleText(){return tr("access_role_"+targetRole.name().toLowerCase(java.util.Locale.ROOT));}
    private void refresh(){
        boolean may=canManage();
        if(grant!=null)grant.active=may;
        if(revoke!=null)revoke.active=may;
        if(role!=null)role.active=may;
        if(user!=null)user.setEditable(may);
        if(claim!=null)claim.active=may&&!data.getBoolean("ownerAssigned");
    }
    private void apply(String action){
        if(!canManage())return;
        var packet=new CompoundTag();
        packet.putUUID("token",data.getUUID("token"));
        packet.putString("action",action);
        if(!"aclClaim".equals(action)){
            try{packet.putUUID("user",UUID.fromString(user.getValue().trim()));}
            catch(IllegalArgumentException ignored){return;}
            if("aclGrant".equals(action))packet.putString("role",targetRole.name());
        }
        LabNetwork.request(pos,true,packet);
    }
    @Override public void tick(){
        super.tick();age++;
        if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());
        if(age==101)refresh();
    }
    @Override public boolean isPauseScreen(){return false;}
    private void text(GuiGraphics g,String value,int dx,int dy,int width,int color){
        g.drawString(font,font.plainSubstrByWidth(value,width),x+dx,y+dy,color,false);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);
        g.fill(x-2,y-2,x+W+2,y+H+2,0xff587782);
        g.fill(x,y,x+W,y+H,0xff21313a);
        g.fill(x,y+30,x+W,y+32,0xff8eb9c4);
        text(g,title.getString(),13,11,W-24,0xfff0f5f7);
        String owner=data.getBoolean("ownerAssigned")?data.getUUID("accessOwner").toString()
                :tr("access_legacy").getString();
        text(g,tr("access_owner").getString()+": "+owner,16,41,357,0xffc5dbe2);
        text(g,tr("access_user").getString(),16,192,333,0xffa8c6d0);
        var list=data.getList("accessDelegates",10);
        for(int i=0;i<Math.min(8,list.size());i++){
            var row=list.getCompound(i);
            if(!row.hasUUID("user"))continue;
            int yy=61+i*15;
            g.fill(x+13,y+yy-2,x+375,y+yy+12,i%2==0?0xff2b404a:0xff283942);
            text(g,row.getUUID("user").toString(),19,yy,249,0xffd7e4e7);
            text(g,row.getString("role"),278,yy,90,0xffaaddbc);
        }
        if(list.size()>8)text(g,"+"+(list.size()-8)+" ...",16,184,160,0xffadbec5);
        if(!canManage())text(g,tr("access_read_only").getString(),16,267,218,0xfff0c69a);
        super.render(g,mx,my,partial);
    }
}
