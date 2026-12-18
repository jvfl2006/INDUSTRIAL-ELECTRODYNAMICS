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
/** World-space volumetric arc channels. Client-only animation and audio,
 * bounded to 96 visible channels and 16 active sound voices. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientArcRenderer{
 private record Visual(Vec3 a,Vec3 b,Vec3 previousA,Vec3 previousB,float intensity,double joules,long received,long seed){}
 private static final Map<Long,Visual> ACTIVE=new LinkedHashMap<>();
 private static final IndustrialAudioLoops<Long,Voice> VOICES=new IndustrialAudioLoops<>(false);
 private static final Map<Long,Hum> CORONAS=new LinkedHashMap<>();
 private static final Map<Long,Hum> HUMS=new LinkedHashMap<>();
 private record Hum(Vec3 pos,float level,long received){}
 private static net.minecraft.client.multiplayer.ClientLevel world;
 private static final boolean DEBUG=Boolean.getBoolean("ied.arc.debug");
 private static long packets,drawn,lastDebug;
 private static final MultiBufferSource.BufferSource ARC_BUFFER=MultiBufferSource.immediate(new BufferBuilder(65536));
 private static boolean finite(Vec3 p){return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);}
 private static void reset(net.minecraft.client.multiplayer.ClientLevel level){if(world==level)return;ArcSurfaceLighting.clear();ACTIVE.clear();HUMS.clear();CORONAS.clear();packets=drawn=lastDebug=0;VOICES.clear();ArcClientAudio.reset(level);world=level;}
 static void accept(LabNetwork.Arc m){
   var mc=Minecraft.getInstance();var l=mc.level;reset(l);if(l==null||!finite(m.a())||!finite(m.b())||!Float.isFinite(m.intensity())||m.a().distanceToSqr(m.b())>64)return;
   if(ACTIVE.size()>=96&&!ACTIVE.containsKey(m.key()))ACTIVE.remove(ACTIVE.keySet().iterator().next());
   packets++;long now=l.getGameTime();var old=ACTIVE.get(m.key());boolean continuous=old!=null&&now-old.received<=3;
   ACTIVE.put(m.key(),new Visual(m.a(),m.b(),continuous?old.a:m.a(),continuous?old.b:m.b(),Math.max(0,Math.min(1,m.intensity())),Double.isFinite(m.joules())?Math.max(0,m.joules()):0,now,m.key()));
   ArcClientAudio.accept(m);
 }
 static void hum(LabNetwork.Hum m){var l=Minecraft.getInstance().level;reset(l);if(l==null||!finite(m.pos())||!Float.isFinite(m.amplitude()))return;
   if(HUMS.size()>=32&&!HUMS.containsKey(m.key()))HUMS.remove(HUMS.keySet().iterator().next());
   HUMS.put(m.key(),new Hum(m.pos(),Math.max(0,Math.min(1,m.amplitude())),l.getGameTime()));
 }
 static void corona(LabNetwork.Corona m){
   var l=Minecraft.getInstance().level;reset(l);if(l==null||!finite(m.pos())||!Float.isFinite(m.amplitude()))return;
   if(CORONAS.size()>=32&&!CORONAS.containsKey(m.key()))CORONAS.remove(CORONAS.keySet().iterator().next());
   CORONAS.put(m.key(),new Hum(m.pos(),Math.max(0,Math.min(1,m.amplitude())),l.getGameTime()));
 }
 private static final class Voice extends AbstractTickableSoundInstance{
   private float targetVolume,targetPitch;
   Voice(boolean hum,Vec3 pos){super(hum?ElectricalSounds.HUM.get():ElectricalSounds.CORONA.get(),SoundSource.BLOCKS,RandomSource.create());looping=true;delay=0;volume=.001f;pitch=1;move(pos);}
   @Override public boolean canStartSilent(){return true;}
   void move(Vec3 p){x=p.x;y=p.y;z=p.z;}
   void update(Vec3 p,float volume,float pitch){move(p);targetVolume=volume;targetPitch=pitch;}
   void finish(){stop();}
   @Override public void tick(){volume+=(targetVolume-volume)*.35f;pitch+=(targetPitch-pitch)*.2f;}
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
   if(event.phase!=TickEvent.Phase.END)return;var mc=Minecraft.getInstance();reset(mc.level);if(world==null||mc.player==null)return;
   long now=world.getGameTime();ACTIVE.values().removeIf(a->now-a.received>4);HUMS.values().removeIf(a->now-a.received>8);CORONAS.values().removeIf(a->CoronaPresentation.fade(now-a.received)<=0);
   var desired=new HashSet<Long>();var listener=mc.player.position();
   ArcClientAudio.tick();
   for(var e:HUMS.entrySet()){var h=e.getValue();if(desired.size()>=4)break;if(h.level<.02||listener.distanceToSqr(h.pos)>576)continue;
    voice(e.getKey()^0x7d4a25b6f0c1e593L,true,h.pos,.10f+.25f*h.level,.85f+.25f*h.level,desired);}
   var corona=new ArrayList<>(CORONAS.entrySet());corona.sort(Comparator.comparingDouble(e->listener.distanceToSqr(e.getValue().pos)));
   for(var e:corona){var h=e.getValue();if(desired.size()>=8||listener.distanceToSqr(h.pos)>256)break;
    float gain=CoronaPresentation.gain(h.level,now-h.received);
    if(gain>0)voice(e.getKey()^0x2d56e3b791f4a203L,false,h.pos,gain,1.25f+.25f*h.level,desired);}
   VOICES.retain(desired);
 }
 private static void voice(long key,boolean hum,Vec3 pos,float volume,float pitch,Set<Long> wanted){
   volume*=IedClientSettings.audioGain()*ArcPriorityMixer.fallback(SoundSource.BLOCKS);if(volume<=0||!IndustrialAudioLoops.enabled(SoundSource.BLOCKS))return;wanted.add(key);
   var v=VOICES.ensure(key,()->new Voice(hum,pos));if(v!=null)v.update(pos,volume,pitch);
 }
 @SubscribeEvent public static void render(RenderLevelStageEvent event){
   // Forge 1.20.1 passes the projection PoseStack at AFTER_LEVEL, not the
   // view PoseStack passed to LevelRenderer. Render in the actual world pass.
   if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
   var mc=Minecraft.getInstance();reset(mc.level);if(world==null||!IedClientSettings.arcs())return;
   var pipeline=ArcShaderBridge.state();if(pipeline==ArcShaderBridge.State.SHADOW)return;
   boolean enhanced=pipeline==ArcShaderBridge.State.ENHANCED&&IedClientSettings.cinematicArcs();
   if(ACTIVE.isEmpty()&&(!enhanced||CORONAS.isEmpty()))return;
   long tick=world.getGameTime();double partial=event.getPartialTick();Vec3 cam=event.getCamera().getPosition();
   var pose=event.getPoseStack().last();var buf=ARC_BUFFER;int count=0;
   var lights=new ArrayList<ArcSurfaceLighting.Light>();
   for(var e:ACTIVE.entrySet()){var arc=e.getValue();double age=tick-arc.received+partial;if(age>4)continue;double u=Math.max(0,Math.min(1,age)),fade=Math.max(0,Math.min(1,1-Math.max(0,age-2)/2));if(fade>0)lights.add(new ArcSurfaceLighting.Light(e.getKey(),arc.previousA.lerp(arc.a,u),arc.previousB.lerp(arc.b,u),arc.joules,fade));}
   ArcSurfaceLighting.render(world,mc.player,buf,pose,cam,tick,lights,enhanced);
   if(enhanced){
    var channels=new ArrayList<CinematicArcRenderer.Arc>();var corona=new ArrayList<CinematicArcRenderer.Corona>();
    for(var arc:ACTIVE.values()){
      double age=tick-arc.received+partial;if(age>4)continue;
      double u=Math.max(0,Math.min(1,age)),fade=Math.max(0,Math.min(1,1-Math.max(0,age-2)/2));
      Vec3 a=arc.previousA.lerp(arc.a,u),b=arc.previousB.lerp(arc.b,u);double len=a.distanceTo(b);
      if(len<.015||len>8||fade<=0)continue;
      Vec3 axis=b.subtract(a);double along=Math.max(0,Math.min(1,cam.subtract(a).dot(axis)/axis.lengthSqr()));
      channels.add(new CinematicArcRenderer.Arc(a,b,arc.seed,tick%100000L+partial,age,arc.joules,fade,cam.distanceTo(a.add(axis.scale(along)))));
    }
    for(var e:CORONAS.entrySet()){var h=e.getValue();float fade=CoronaPresentation.fade(tick-h.received+partial);if(fade>0)corona.add(new CinematicArcRenderer.Corona(h.pos,e.getKey(),h.level*fade,tick-h.received+partial));}
    count=CinematicArcRenderer.render(buf,pose,cam,channels,corona,IedClientSettings.sparks());drawn+=count;
    if(DEBUG&&tick-lastDebug>=40){lastDebug=tick;LogUtils.getLogger().info("IED cinematic arcs: packets={}, active={}, submitted={}, stage={}",packets,ACTIVE.size(),count,event.getStage());}return;
   }
   var volumes=new ArrayList<Draw>();
   for(var arc:ACTIVE.values()){
    double age=tick-arc.received+partial;if(age>4)continue;
    double u=Math.max(0,Math.min(1,age)),fade=Math.max(0,Math.min(1,1-Math.max(0,age-2)/2));
    Vec3 a=arc.previousA.lerp(arc.a,u),b=arc.previousB.lerp(arc.b,u);
    double length=a.distanceTo(b),distance=Math.min(a.distanceToSqr(cam),b.distanceToSqr(cam));
    if(length<.015||length>8||distance>4096||fade<=0)continue;
    double time=tick%100000L+partial;
    var geo=ArcVolumeGeometry.build(a,b,arc.seed,time,arc.intensity,distance<1024);
    double radius=(.008+.014*arc.intensity)*(.90+.10*Math.sin(time*2.7+arc.seed%31));
    volumes.add(new Draw(geo,radius,fade,a,b));count++;
   }
   if(volumes.isEmpty())return;
   // Draw the soft additive shell before the narrower alpha-blended core.
   var glow=buf.getBuffer(ArcRenderType.GLOW);
   for(var d:volumes){tube(glow,pose,cam,d.geometry.main(),d.radius*3.2,86,70,255,alpha(22,d.fade));tube(glow,pose,cam,d.geometry.main(),d.radius*1.65,146,135,255,alpha(100,d.fade));
     for(var p:d.geometry.branches())tube(glow,pose,cam,p,d.radius*2.0,111,95,255,alpha(65,d.fade));}
   buf.endBatch(ArcRenderType.GLOW);
   var core=buf.getBuffer(ArcRenderType.CORE);
   for(var d:volumes){tube(core,pose,cam,d.geometry.main(),d.radius*.62,247,251,255,alpha(255,d.fade));
    for(var p:d.geometry.branches())tube(core,pose,cam,p,d.radius*.75,218,226,255,alpha(225,d.fade));
    if(ANCHORS){marker(core,pose,cam,d.a,80,255,110);marker(core,pose,cam,d.b,255,140,65);}
   }
   buf.endBatch(ArcRenderType.CORE);drawn+=count;
   if(DEBUG&&tick-lastDebug>=40){lastDebug=tick;LogUtils.getLogger().info("IED arcs: packets={}, active={}, submittedChannels={}, totalSubmissions={}, stage={}, view={}",packets,ACTIVE.size(),count,drawn,event.getStage(),pose.pose());}
 }
 private static final boolean ANCHORS=Boolean.getBoolean("ied.arc.anchors");
 private record Draw(ArcVolumeGeometry.Geometry geometry,double radius,double fade,Vec3 a,Vec3 b){}
 private static int alpha(int a,double fade){return Math.max(0,Math.min(255,(int)Math.round(a*fade)));}
 private static void marker(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,Vec3 p,int r,int g,int b){
   for(Vec3 axis:new Vec3[]{new Vec3(.07,0,0),new Vec3(0,.07,0),new Vec3(0,0,.07)}){
    var path=ArcVolumeGeometry.path(new Vec3[]{p.subtract(axis),p.add(axis)},new double[]{1,1});
    tube(v,pose,cam,path,.014,r,g,b,255);
   }
 }
 private static void tube(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,ArcVolumeGeometry.Path path,double radius,int r,int g,int b,int a){
   if(a<=0)return;
   for(int i=0;i<path.centers().length-1;i++)for(int j=0;j<ArcVolumeGeometry.SIDES;j++){
    int next=(j+1)%ArcVolumeGeometry.SIDES;
    vertex(v,pose,cam,ArcVolumeGeometry.vertex(path,i,j,radius),r,g,b,a);
    vertex(v,pose,cam,ArcVolumeGeometry.vertex(path,i,next,radius),r,g,b,a);
    vertex(v,pose,cam,ArcVolumeGeometry.vertex(path,i+1,next,radius),r,g,b,a);
    vertex(v,pose,cam,ArcVolumeGeometry.vertex(path,i+1,j,radius),r,g,b,a);
   }
 }
 private static void vertex(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,Vec3 world,int r,int g,int b,int a){
   // Exactly one camera translation, in double precision. The world pass
   // supplies view rotation; do not mutate the event matrix or framebuffer.
   Vec3 q=ArcVolumeGeometry.relative(world,cam);
   v.vertex(pose.pose(),(float)q.x,(float)q.y,(float)q.z).color(r,g,b,a).endVertex();
 }
}
