package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientArcRenderer{
 private record Visual(Vec3 a,Vec3 b,float intensity,long until,long seed){}
 private static final Map<Long,Visual> ACTIVE=new LinkedHashMap<>();
 private static net.minecraft.client.multiplayer.ClientLevel world;
 static void accept(LabNetwork.Arc m){
   var level=Minecraft.getInstance().level;if(level==null)return;
   if(world!=level){ACTIVE.clear();world=level;}
   if(ACTIVE.size()>=96&&!ACTIVE.containsKey(m.key()))ACTIVE.remove(ACTIVE.keySet().iterator().next());
   ACTIVE.put(m.key(),new Visual(m.a(),m.b(),m.intensity(),level.getGameTime()+3,m.key()));
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent event){
   if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
   var mc=Minecraft.getInstance();if(mc.level==null||mc.level!=world){ACTIVE.clear();world=mc.level;return;}
   long tick=mc.level.getGameTime();ACTIVE.values().removeIf(a->a.until<tick);if(ACTIVE.isEmpty())return;
   Vec3 cam=event.getCamera().getPosition();PoseStack ps=event.getPoseStack();ps.pushPose();ps.translate(-cam.x,-cam.y,-cam.z);
   var buf=mc.renderBuffers().bufferSource();var v=buf.getBuffer(RenderType.lines());var pose=ps.last();
   for(var arc:ACTIVE.values()){
     int segments=Math.max(5,Math.min(30,(int)(arc.a.distanceTo(arc.b)*9)));
     var random=new Random(arc.seed^(tick*31L+(long)(event.getPartialTick()*3)));
     Vec3 previous=arc.a,dir=arc.b.subtract(arc.a).normalize();
     Vec3 normal=dir.cross(new Vec3(0,1,0));if(normal.lengthSqr()<.01)normal=dir.cross(new Vec3(1,0,0));normal=normal.normalize();Vec3 second=dir.cross(normal);
     for(int j=1;j<=segments;j++){double t=(double)j/segments,scale=Math.sin(Math.PI*t)*(.07+.17*arc.intensity);
       Vec3 next=j==segments?arc.b:arc.a.lerp(arc.b,t).add(normal.scale((random.nextDouble()-.5)*scale)).add(second.scale((random.nextDouble()-.5)*scale));
       segment(v,pose,previous,next,125,187,255,220);segment(v,pose,previous.add(normal.scale(.012)),next.add(normal.scale(.012)),244,252,255,255);
       if(j<segments&&j%4==0&&arc.intensity>.35){Vec3 fork=next.add(normal.scale((random.nextDouble()-.5)*.5)).add(second.scale((random.nextDouble()-.5)*.4));segment(v,pose,next,fork,132,177,255,160);}previous=next;
     }
   }buf.endBatch(RenderType.lines());ps.popPose();
 }
 private static void segment(VertexConsumer out,PoseStack.Pose p,Vec3 a,Vec3 b,int r,int g,int blue,int alpha){
   Vec3 n=b.subtract(a).normalize();if(n.lengthSqr()<.001)return;
   out.vertex(p.pose(),(float)a.x,(float)a.y,(float)a.z).color(r,g,blue,alpha).normal(p.normal(),(float)n.x,(float)n.y,(float)n.z).endVertex();
   out.vertex(p.pose(),(float)b.x,(float)b.y,(float)b.z).color(r,g,blue,alpha).normal(p.normal(),(float)n.x,(float)n.y,(float)n.z).endVertex();
 }
}
