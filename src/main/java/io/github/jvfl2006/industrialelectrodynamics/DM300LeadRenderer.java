package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.base.IElectric;

/** Render both test leads in world space for the wearer and nearby observers.
 * Hand roots are estimated from the view/body pose; terminal tips use actual geometry. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE,value=Dist.CLIENT)
public final class DM300LeadRenderer {
    private static final MultiBufferSource.BufferSource BUFFER=MultiBufferSource.immediate(new BufferBuilder(65536));
    private record Root(Vec3 hand,Vec3 right,Vec3 forward){}
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        var cam=event.getCamera().getPosition();var pose=event.getPoseStack().last();
        float partial=event.getPartialTick();var v=BUFFER.getBuffer(DM300LeadRenderType.LEADS);int count=0;
        for(Player p:mc.level.players()){
            if(p.isSpectator()||!p.isAlive()||p.distanceToSqr(mc.player)>48*48||count>=32)continue;
            boolean main=p.getMainHandItem().getItem() instanceof DM300Item;
            ItemStack stack=main?p.getMainHandItem():p.getOffhandItem();
            if(!(stack.getItem() instanceof DM300Item))continue;
            var cfg=DM300Item.data(stack);var mode=DM300Item.mode(stack);
            if(!mode.probes)continue;
            boolean local=p==mc.player&&mc.options.getCameraType().isFirstPerson();
            double side=(main?(p.getMainArm()==HumanoidArm.RIGHT):(p.getMainArm()==HumanoidArm.LEFT))?1:-1;
            Root root=root(p,partial,local,side);
            for(int j=0;j<2;j++){
                boolean red=j==0;String key=red?"red":"black";
                Vec3 plug=root.hand.add(root.right.scale(local?(red?-.033:.033):(red?.06:-.05)));
                Vec3 target=target(p,cfg,key);
                if(target!=null&&!DM300LeadGeometry.reachable(p.getEyePosition(partial),target))target=null;
                Vec3 tip=target==null?root.hand.add(root.right.scale(red?.24:-.21)).add(root.forward.scale(.12)).add(0,-.23,0):target;
                Vec3 direction=target==null?new Vec3(0,-1,0):tip.subtract(plug).normalize();
                if(direction.lengthSqr()<1e-6)direction=new Vec3(0,-1,0);
                Vec3 shaft=tip.subtract(direction.scale(.10)),handle=tip.subtract(direction.scale(.27));
                int color=red?0xc52e35:0x22272c;
                tube(v,pose,cam,DM300LeadGeometry.cable(plug,handle),DM300LeadGeometry.LEAD_RADIUS,color);
                tube(v,pose,cam,DM300LeadGeometry.section(handle,shaft,1,1),.034,color);
                Vec3 collar=shaft.subtract(direction.scale(.035));
                tube(v,pose,cam,DM300LeadGeometry.section(collar,shaft,1,1),.043,color);
                tube(v,pose,cam,DM300LeadGeometry.section(shaft,tip,1,.25),.013,0xc8d2d7);
                count++;
            }
        }
        BUFFER.endBatch(DM300LeadRenderType.LEADS);
    }
    private static Root root(Player p,float partial,boolean first,double side){
        Vec3 forward=p.getViewVector(partial);Vec3 right=new Vec3(-forward.z,0,forward.x).normalize();
        if(right.lengthSqr()<1e-6)right=new Vec3(1,0,0);
        if(first){
            // World-space counterpart of the held-item pose. The item itself has baked plugs.
            Vec3 up=right.cross(forward).normalize();
            return new Root(p.getEyePosition(partial).add(forward.scale(.70)).add(right.scale(.29*side-.035)).add(up.scale(-.43)),right,forward);
        }
        double yaw=Math.toRadians(net.minecraft.util.Mth.rotLerp(partial,p.yBodyRotO,p.yBodyRot));
        forward=new Vec3(-Math.sin(yaw),0,Math.cos(yaw));right=new Vec3(-forward.z,0,forward.x);
        Vec3 body=p.getPosition(partial);
        return new Root(body.add(0,1.02,0).add(right.scale(.37*side)).add(forward.scale(.19)),right,forward);
    }
    private static Vec3 target(Player p,CompoundTag cfg,String key){
        var l=p.level();if(!cfg.contains(key,10)||!l.dimension().location().toString().equals(cfg.getString("dimension")))return null;
        var t=cfg.getCompound(key);var pos=BlockPos.of(t.getLong("pos"));int id=t.getInt("terminal");
        if(!l.hasChunkAt(pos)||id<0||id>=32)return null;
        if(l.getBlockState(pos).getBlock() instanceof IedTerminalProvider)return NativeEffectGeometry.point(l,pos,id);
        var e=IElectric.getAt(l,pos);if(e==null||id>=e.terminalCount())return null;
        return IElectric.getTerminalPos(l,pos,id);
    }
    private static void tube(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,ArcVolumeGeometry.Path path,double radius,int rgb){
        for(int k=0;k<path.centers().length-1;k++)for(int j=0;j<ArcVolumeGeometry.SIDES;j++){
            int next=(j+1)%ArcVolumeGeometry.SIDES;double shade=.70+.30*Math.cos((j+.5)*2*Math.PI/ArcVolumeGeometry.SIDES);
            int r=(int)(((rgb>>16)&255)*shade),g=(int)(((rgb>>8)&255)*shade),b=(int)((rgb&255)*shade);
            vertex(v,pose,cam,ArcVolumeGeometry.vertex(path,k,j,radius),r,g,b);
            vertex(v,pose,cam,ArcVolumeGeometry.vertex(path,k,next,radius),r,g,b);
            vertex(v,pose,cam,ArcVolumeGeometry.vertex(path,k+1,next,radius),r,g,b);
            vertex(v,pose,cam,ArcVolumeGeometry.vertex(path,k+1,j,radius),r,g,b);
        }
    }
    private static void vertex(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,Vec3 p,int r,int g,int b){
        var q=p.subtract(cam);v.vertex(pose.pose(),(float)q.x,(float)q.y,(float)q.z).color(r,g,b,255).endVertex();
    }
}
