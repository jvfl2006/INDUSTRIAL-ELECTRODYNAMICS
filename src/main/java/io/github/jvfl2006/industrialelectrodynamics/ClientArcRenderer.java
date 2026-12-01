package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
/** Additive, camera-facing world-space ribbons. Client-only animation and audio,
 * bounded to 96 visible channels and 16 active sound voices. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientArcRenderer{
 private record Visual(Vec3 a,Vec3 b,Vec3 previousA,Vec3 previousB,float intensity,long received,long seed){}
 private static final Map<Long,Visual> ACTIVE=new LinkedHashMap<>();
 private static final Map<Long,Voice> VOICES=new HashMap<>();
 private static final Map<Long,Hum> HUMS=new LinkedHashMap<>();
 private record Hum(Vec3 pos,float level,long received){}
 private static net.minecraft.client.multiplayer.ClientLevel world;
 private static final boolean DEBUG=Boolean.getBoolean("ied.arc.debug");
 private static long packets,drawn,lastDebug;
 private static final MultiBufferSource.BufferSource ARC_BUFFER=MultiBufferSource.immediate(new BufferBuilder(65536));
 private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
 private static void reset(net.minecraft.client.multiplayer.ClientLevel level){if(world==level)return;ACTIVE.clear();HUMS.clear();packets=drawn=lastDebug=0;for(var v:VOICES.values())v.finish();VOICES.clear();world=level;}
 static void accept(LabNetwork.Arc m){
   var mc=Minecraft.getInstance();var l=mc.level;reset(l);if(l==null||!finite(m.a())||!finite(m.b())||!Float.isFinite(m.intensity())||m.a().distanceToSqr(m.b())>64)return;
   if(ACTIVE.size()>=96&&!ACTIVE.containsKey(m.key()))ACTIVE.remove(ACTIVE.keySet().iterator().next());
   packets++;long now=l.getGameTime();var old=ACTIVE.get(m.key());boolean continuous=old!=null&&now-old.received<=3;
   ACTIVE.put(m.key(),new Visual(m.a(),m.b(),continuous?old.a:m.a(),continuous?old.b:m.b(),Math.max(0,Math.min(1,m.intensity())),now,m.key()));
 }
 static void hum(LabNetwork.Hum m){var l=Minecraft.getInstance().level;reset(l);if(l==null||!finite(m.pos())||!Float.isFinite(m.amplitude()))return;
   if(HUMS.size()>=32&&!HUMS.containsKey(m.key()))HUMS.remove(HUMS.keySet().iterator().next());
   HUMS.put(m.key(),new Hum(m.pos(),Math.max(0,Math.min(1,m.amplitude())),l.getGameTime()));
 }
 private static final class Voice extends AbstractTickableSoundInstance{
   private float targetVolume,targetPitch;
   Voice(boolean hum,Vec3 pos){super(hum?ElectricalSounds.HUM.get():ElectricalSounds.ARC.get(),SoundSource.BLOCKS,RandomSource.create());looping=true;delay=0;volume=.001f;pitch=1;move(pos);}
   void move(Vec3 p){x=p.x;y=p.y;z=p.z;}
   void update(Vec3 p,float volume,float pitch){move(p);targetVolume=volume;targetPitch=pitch;}
   void finish(){stop();}
   @Override public void tick(){volume+=(targetVolume-volume)*.35f;pitch+=(targetPitch-pitch)*.2f;}
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
   if(event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();reset(mc.level);if(world==null||mc.player==null)return;
   long now=world.getGameTime();ACTIVE.values().removeIf(a->now-a.received>4);HUMS.values().removeIf(a->now-a.received>8);
   var desired=new HashSet<Long>();var listener=mc.player.position();
   var arcs=new ArrayList<>(ACTIVE.entrySet());arcs.sort(Comparator.comparingDouble(e->listener.distanceToSqr(e.getValue().a.lerp(e.getValue().b,.5))));
   for(var e:arcs){var a=e.getValue();Vec3 pos=a.a.lerp(a.b,.5);if(desired.size()>=12||listener.distanceToSqr(pos)>576)break;
    voice(e.getKey(),false,pos,(.10f+.52f*a.intensity),.88f+.2f*a.intensity,desired);}
   for(var e:HUMS.entrySet()){var h=e.getValue();if(desired.size()>=16)break;if(h.level<.02||listener.distanceToSqr(h.pos)>576)continue;
    voice(e.getKey()^0x7d4a25b6f0c1e593L,true,h.pos,.10f+.25f*h.level,.85f+.25f*h.level,desired);}
   for(var it=VOICES.entrySet().iterator();it.hasNext();){var e=it.next();if(!desired.contains(e.getKey())){e.getValue().finish();it.remove();}}
 }
 private static void voice(long key,boolean hum,Vec3 pos,float volume,float pitch,Set<Long> wanted){
   wanted.add(key);var mc=Minecraft.getInstance();var v=VOICES.get(key);
   if(v==null||v.isStopped()){v=new Voice(hum,pos);VOICES.put(key,v);v.update(pos,volume,pitch);mc.getSoundManager().play(v);}else v.update(pos,volume,pitch);
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent event){
   if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
   var mc=Minecraft.getInstance();reset(mc.level);if(world==null||ACTIVE.isEmpty())return;
   long tick=world.getGameTime();double partial=event.getPartialTick();Vec3 cam=event.getCamera().getPosition();
   PoseStack ps=event.getPoseStack();ps.pushPose();
   try {
   var buf=ARC_BUFFER;var pose=ps.last();
   var v=buf.getBuffer(ArcRenderType.CHANNEL);int count=0;
   for(var arc:ACTIVE.values()){
    double age=tick-arc.received+partial;if(age>4)continue;
    double u=Math.max(0,Math.min(1,age)),fade=Math.max(0,Math.min(1,1-Math.max(0,age-2)/2));
    Vec3 a=arc.previousA.lerp(arc.a,u),b=arc.previousB.lerp(arc.b,u);double length=a.distanceTo(b);if(length<.015||a.distanceToSqr(cam)>4096&&b.distanceToSqr(cam)>4096)continue;
    int segments=Math.max(6,Math.min(32,(int)Math.ceil(length*12)));Vec3 dir=b.subtract(a).normalize();
    Vec3 normal=dir.cross(new Vec3(0,1,0));if(normal.lengthSqr()<.01)normal=dir.cross(new Vec3(1,0,0));normal=normal.normalize();Vec3 second=dir.cross(normal);
    var rng=new Random(arc.seed);double time=(tick%100000L+partial)*1.2;
    Vec3[] pts=new Vec3[segments+1];pts[0]=a;pts[segments]=b;
    for(int j=1;j<segments;j++){double t=(double)j/segments,scale=Math.sin(Math.PI*t)*Math.min(length*.23,.09+.22*arc.intensity);double p=rng.nextDouble()*6.283,q=rng.nextDouble()*6.283;
      pts[j]=a.lerp(b,t).add(normal.scale(Math.sin(time*1.7+p)*scale)).add(second.scale(Math.cos(time*1.3+q)*scale));}
    count++;
    double width=(.018+.032*arc.intensity)*(.82+.18*Math.sin(time*3+arc.seed%31));
    for(int j=1;j<=segments;j++){layers(v,pose,cam,pts[j-1],pts[j],width,fade);
      if(j%5==0&&j<segments-2&&arc.intensity>.25){Vec3 start=pts[j],end=start.add(dir.scale(length*.14)).add(normal.scale((rng.nextDouble()-.5)*length*.46)).add(second.scale((rng.nextDouble()-.5)*length*.46));
        Vec3 mid=start.lerp(end,.55).add(second.scale(Math.sin(time+j)*.07));layers(v,pose,cam,start,mid,width*.55,fade*.65);layers(v,pose,cam,mid,end,width*.28,fade*.38);}
    }
   }
   buf.endBatch(ArcRenderType.CHANNEL);drawn+=count;
   if(DEBUG&&tick-lastDebug>=40){lastDebug=tick;LogUtils.getLogger().info("IED arcs: packets={}, active={}, submittedChannels={}, renderedFrames={}",packets,ACTIVE.size(),count,drawn);}
   }finally{ps.popPose();}
 }
 private static void layers(VertexConsumer v,PoseStack.Pose p,Vec3 cam,Vec3 a,Vec3 b,double w,double fade){
   ribbon(v,p,cam,a,b,w*5.0,75,55,255,(int)(16*fade));ribbon(v,p,cam,a,b,w*2.2,135,98,255,(int)(65*fade));ribbon(v,p,cam,a,b,w,198,206,255,(int)(170*fade));ribbon(v,p,cam,a,b,w*.45,255,255,255,(int)(255*fade));
 }
 private static void ribbon(VertexConsumer v,PoseStack.Pose p,Vec3 cam,Vec3 a,Vec3 b,double w,int r,int g,int bl,int alpha){
   Vec3 d=b.subtract(a);if(d.lengthSqr()<1e-9||alpha<=0)return;
   Vec3 n=d.cross(cam.subtract(a.lerp(b,.5)));if(n.lengthSqr()<1e-10)n=d.cross(new Vec3(0,1,0));if(n.lengthSqr()<1e-10)n=d.cross(new Vec3(1,0,0));n=n.normalize().scale(w);
   for(Vec3 q:new Vec3[]{a.add(n),a.subtract(n),b.subtract(n),b.add(n)}){
    Vec3 relative=q.subtract(cam); // subtract in double precision before conversion to float
    v.vertex(p.pose(),(float)relative.x,(float)relative.y,(float)relative.z).color(r,g,bl,alpha).endVertex();
   }
 }
}
