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
 private record Visual(Vec3 a,Vec3 b,Vec3 previousA,Vec3 previousB,float intensity,long received,long until,long seed){}
 private static final Map<Long,Visual> ACTIVE=new LinkedHashMap<>();
 private static net.minecraft.client.multiplayer.ClientLevel world;
 static void accept(LabNetwork.Arc m){
   var level=Minecraft.getInstance().level;if(level==null)return;
   if(world!=level){ACTIVE.clear();world=level;}
   if(ACTIVE.size()>=96&&!ACTIVE.containsKey(m.key()))ACTIVE.remove(ACTIVE.keySet().iterator().next());
   long now=level.getGameTime();var old=ACTIVE.get(m.key());
   boolean continuous=old!=null&&now-old.received<=2;
   ACTIVE.put(m.key(),new Visual(m.a(),m.b(),continuous?old.a:m.a(),continuous?old.b:m.b(),m.intensity(),now,now+3,m.key()));
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent event){
   if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
   var mc=Minecraft.getInstance();if(mc.level==null||mc.level!=world){ACTIVE.clear();world=mc.level;return;}
   long tick=mc.level.getGameTime();ACTIVE.values().removeIf(a->a.until<tick);if(ACTIVE.isEmpty())return;
   Vec3 cam=event.getCamera().getPosition();PoseStack ps=event.getPoseStack();ps.pushPose();ps.translate(-cam.x,-cam.y,-cam.z);
   var buf=mc.renderBuffers().bufferSource();var v=buf.getBuffer(RenderType.lines());var pose=ps.last();
   double partial=event.getPartialTick();
   for(var arc:ACTIVE.values()){
     double u=Math.max(0,Math.min(1,tick-arc.received+partial));
     Vec3 a=arc.previousA.lerp(arc.a,u),b=arc.previousB.lerp(arc.b,u);
     double length=a.distanceTo(b);if(length<.015)continue;
     int segments=Math.max(5,Math.min(30,(int)(length*9)));
     Vec3 previous=a,dir=b.subtract(a).normalize();
     Vec3 normal=dir.cross(new Vec3(0,1,0));if(normal.lengthSqr()<.01)normal=dir.cross(new Vec3(1,0,0));normal=normal.normalize();Vec3 second=dir.cross(normal);
     var random=new Random(arc.seed);
     double time=(tick%100000L+partial)*.9;
     for(int j=1;j<=segments;j++){
       double t=(double)j/segments,scale=Math.sin(Math.PI*t)*Math.min(length*.25,.07+.17*arc.intensity);
       // Stable branch topology, oscillating control points, no frame-wise reseeding.
       double p=random.nextDouble()*2*Math.PI,q=random.nextDouble()*2*Math.PI;
       double n=Math.sin(time*1.4+p)*scale*.8,d=Math.sin(time*1.1+q)*scale*.8;
       Vec3 next=j==segments?b:a.lerp(b,t).add(normal.scale(n)).add(second.scale(d));
       segment(v,pose,previous,next,125,187,255,(int)(145+75*arc.intensity));
       segment(v,pose,previous.add(normal.scale(.008)),next.add(normal.scale(.008)),244,252,255,255);
       if(j<segments&&j%4==0&&arc.intensity>.35){
          Vec3 fork=next.add(normal.scale(Math.sin(time+p)*scale*2.5)).add(second.scale(Math.cos(time+q)*scale*2));
          segment(v,pose,next,fork,132,177,255,160);
       }previous=next;
     }
   }buf.endBatch(RenderType.lines());ps.popPose();
 }
 private static void segment(VertexConsumer out,PoseStack.Pose p,Vec3 a,Vec3 b,int r,int g,int blue,int alpha){
   Vec3 n=b.subtract(a).normalize();if(n.lengthSqr()<.001)return;
   out.vertex(p.pose(),(float)a.x,(float)a.y,(float)a.z).color(r,g,blue,alpha).normal(p.normal(),(float)n.x,(float)n.y,(float)n.z).endVertex();
   out.vertex(p.pose(),(float)b.x,(float)b.y,(float)b.z).color(r,g,blue,alpha).normal(p.normal(),(float)n.x,(float)n.y,(float)n.z).endVertex();
 }
}
