package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.io.*;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkMeshPlan.Group;

/** Segmented virtual machine renderer. Each casing/bearing anchor is independent
 * of the supervisor's render chunk. Render data is immutable and never writes physics. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class LeviathanMeshRenderer implements BlockEntityRenderer<LeviathanPartEntity>{
 private static final String NS=IndustrialElectrodynamics.MOD_ID;
 private static final ResourceLocation ATLAS=new ResourceLocation(NS,"textures/leviathan/material_atlas.png");
 private record Batch(int id,List<Group> groups,int quads){}
 private record Section(List<Batch> batches,List<Batch> closed,List<Group> source){}
 // Visibility and transform are independent: bit 0 inside, bit 1 cover;
 // transform 0 static, 1 rotor, 2 valve. Group once at mesh load, not each frame.

 private static Section batch(List<Group> groups){
  Map<Integer,List<Group>> sorted=new TreeMap<>();
  for(Group g:groups)sorted.computeIfAbsent(LeviathanRenderPolicy.batchId(g.name()),k->new ArrayList<>()).add(g);
  var batches=new ArrayList<Batch>();
  for(var e:sorted.entrySet())batches.add(new Batch(e.getKey(),List.copyOf(e.getValue()),e.getValue().stream().mapToInt(g->g.data().length/15).sum()));
  var closed=new ArrayList<Batch>();var fixed=new ArrayList<Group>();int quads=0;
  for(var batch:batches){
   if(batch.id()==0||batch.id()==2){fixed.addAll(batch.groups());quads+=batch.quads();}
   else if((batch.id()&3)!=1)closed.add(batch);
  }
  if(quads>0)closed.add(new Batch(12,List.copyOf(fixed),quads));
  return new Section(List.copyOf(batches),List.copyOf(closed),List.copyOf(groups));
 }
 private static final boolean PROFILE=Boolean.getBoolean("ied.leviathan.profileRenderer");
 private static long profileCalls,profileQuads,profileNanos,profileSince;
 private static long berBatches,berStatic,berAnimated,berNanos;
 record BerCounts(long batches,long staticQuads,long animatedQuads,long nanos){}
 static BerCounts berCounts(){return new BerCounts(berBatches,berStatic,berAnimated,berNanos);}
 private static void profile(long start,long quads){
  long now=System.nanoTime();if(profileSince==0)profileSince=now;
  profileCalls++;profileQuads+=quads;profileNanos+=now-start;
  if(now-profileSince>=5_000_000_000L){
   com.mojang.logging.LogUtils.getLogger().info("IED_LEVIATHAN_BER_PROFILE: batches={} quads={} cpuNs={}",profileCalls,profileQuads,profileNanos);
   profileCalls=profileQuads=profileNanos=0;profileSince=now;
  }
 }
 private static final RenderType TYPE=RenderType.entityCutoutNoCull(ATLAS);
 private static net.minecraft.client.renderer.culling.Frustum frustum;
 @Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
 public static final class WorldRenderEvents{
  @SubscribeEvent public static void frame(net.minecraftforge.event.TickEvent.RenderTickEvent event){
   if(event.phase==net.minecraftforge.event.TickEvent.Phase.START)LeviathanOculusCache.beginFrame();
  }
  @SubscribeEvent public static void stage(net.minecraftforge.client.event.RenderLevelStageEvent event){
   if(event.getStage()==net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY)frustum=event.getFrustum();
   if(event.getStage()==net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL)frustum=null;
  }
 }
 private static final Map<String,Section> CACHE=new HashMap<>();
 private static final Map<List<Group>,Section> REMAINING=new LinkedHashMap<>(64,.75f,true){
  @Override protected boolean removeEldestEntry(Map.Entry<List<Group>,Section> e){return size()>128;}
 };
 private static final Map<LeviathanPartEntity,LodState> LODS=new WeakHashMap<>();
 private static final class LodState{int exterior=-1,interior=-1;boolean all,compat,sweep;LeviathanRenderPolicy.Quality quality;}
 private static final Map<UUID,Clock> CLOCKS=new LinkedHashMap<>();
 private static final Set<String> MISSING=new HashSet<>();
 private static final class Clock{double time,phase,display,opening,cover;boolean initialized;}
 private static final Map<UUID,String> INSPECTION=new LinkedHashMap<>();
 public static void setInspection(UUID id,String body){
  if(id==null)return;if(body!=null&&!body.isEmpty())LeviathanTerrainRenderer.clearOwner(id);if(body==null||body.isEmpty())INSPECTION.remove(id);else INSPECTION.put(id,body);
  while(INSPECTION.size()>64)INSPECTION.remove(INSPECTION.keySet().iterator().next());
 }
 public static String inspection(UUID id){return INSPECTION.getOrDefault(id,"");}
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){event.registerBlockEntityRenderer(LeviathanRegistry.ENTITY.get(),ctx->new LeviathanMeshRenderer());}
 @SubscribeEvent public static void shaders(net.minecraftforge.client.event.RegisterShadersEvent event){
  LeviathanGpuCache.installShader(null);
  try{event.registerShader(new ShaderInstance(event.getResourceProvider(),new ResourceLocation(NS,"leviathan_gpu"),DefaultVertexFormat.NEW_ENTITY),LeviathanGpuCache::installShader);}
  catch(IOException|RuntimeException ex){com.mojang.logging.LogUtils.getLogger().error("IED Leviathan GPU shader unavailable; compatibility renderer selected",ex);}
 }
 @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event){
  event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener)manager->{CACHE.clear();VERTICES.clear();MISSING.clear();CLOCKS.clear();LODS.clear();LeviathanGpuCache.clear();LeviathanOculusCache.clear();REMAINING.clear();LeviathanTerrainRenderer.clear();});
 }
 private static Section mesh(String key){
  var cached=CACHE.get(key);if(cached!=null)return cached;if(MISSING.contains(key))return null;
  var resource=new ResourceLocation(NS,"leviathan/mesh/"+key+".bin.gz");
  try(var input=Minecraft.getInstance().getResourceManager().getResource(resource).orElseThrow().open()){
   var result=batch(LeviathanChunkMeshPlan.read(input));CACHE.put(key,result);return result;
  }catch(Exception e){MISSING.add(key);com.mojang.logging.LogUtils.getLogger().error("IED: cannot load Leviathan mesh {}",key,e);return null;}
 }
 private static String section(LeviathanPartEntity e){
  int x=e.visualAnchorX();
  return switch(e.role()){
   case HP_ROTOR->x==7?"hp_ip":null;
   case LP_ROTOR->switch(x){case 17->"lp_a";case 27->"lp_b";case 37->"lp_c";default->null;};
   case BEARING->switch(x){case 1->"bearing_0";case 12->"bearing_1";case 22->"bearing_2";case 32->"bearing_3";case 41->"bearing_4";default->null;};
   default->null;
  };
 }
 private static Clock animation(LeviathanPartEntity e,float partial){
  UUID id=e.visualOwner();if(id==null||e.getLevel()==null)return new Clock();
  var clock=CLOCKS.computeIfAbsent(id,k->new Clock());
  while(CLOCKS.size()>128)CLOCKS.remove(CLOCKS.keySet().iterator().next());
  double now=e.getLevel().getGameTime()+partial;
  boolean reset=!clock.initialized||now<clock.time||now-clock.time>20;
  double rpm=Math.max(0,LeviathanTerrainSmoke.visualRpm(e));
  // Compress high-speed visual rotation to avoid reverse strobing at common FPS.
  // The authoritative SI RPM and physical energy are not modified.
  double display=rpm<=120?rpm:Math.min(420,120+Math.sqrt(rpm-120)*6);
  double opening=Math.max(0,Math.min(1,LeviathanTerrainSmoke.visualOpening(e))),cover=LeviathanTerrainSmoke.visualMaintenance(e)?1:0;
  if(reset){clock.time=now;clock.phase=e.visualPhase();clock.display=display;clock.opening=opening;clock.cover=cover;clock.initialized=true;return clock;}
  double dt=Math.max(0,Math.min(2,now-clock.time));
  if(dt>0){double blend=-Math.expm1(-dt/3);double previous=clock.display;clock.display+=(display-clock.display)*blend;clock.opening+=(opening-clock.opening)*blend;clock.cover+=Math.max(-dt/20,Math.min(dt/20,cover-clock.cover));clock.phase+=(previous+clock.display)*.5*dt/1200;clock.phase-=Math.floor(clock.phase);clock.time=now;}
  return clock;
 }
 // Actual local section extent, including raised maintenance cover. Conservative across all LODs.
 private static net.minecraft.world.phys.AABB sectionBounds(LeviathanPartEntity e,String section){
  int anchor=e.visualAnchorX();
  double lo=switch(section){case "bearing_0"->0;case "hp_ip"->3;case "bearing_1"->11;case "lp_a"->13;case "bearing_2"->21;case "lp_b"->23;case "bearing_3"->31;case "lp_c"->33;default->41;};
  double hi=switch(section){case "bearing_0"->3;case "hp_ip"->11;case "bearing_1"->13;case "lp_a"->21;case "bearing_2"->23;case "lp_b"->31;case "bearing_3"->33;case "lp_c"->41;default->43;};
  double x=e.getBlockPos().getX()+.5,z=e.getBlockPos().getZ()+.5,y=e.getBlockPos().getY()-5;
  int dx=e.facing().getStepX(),dz=e.facing().getStepZ();
  double a=lo-anchor-.5,b=hi-anchor-.5;
  return new net.minecraft.world.phys.AABB(x+Math.min(dx*a,dx*b)-Math.abs(dz)*5.5-.1,y-.1,z+Math.min(dz*a,dz*b)-Math.abs(dx)*5.5-.1,
    x+Math.max(dx*a,dx*b)+Math.abs(dz)*5.5+.1,y+12.6,z+Math.max(dz*a,dz*b)+Math.abs(dx)*5.5+.1);
 }
 @Override public void render(LeviathanPartEntity e,float partial,PoseStack stack,MultiBufferSource buffers,int light,int overlay){
  if(!e.visualFormed())return;
  String section=section(e);if(section==null)return;
  LeviathanSoundscape.observe(e,section);
  LeviathanOculusCache.updatePass();
  if(frustum!=null&&!LeviathanOculusCache.shadowPass()&&!frustum.isVisible(sectionBounds(e,section)))return;
  var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
  double distance=camera.distanceToSqr(e.getBlockPos().getX()+.5,e.getBlockPos().getY()+.5,e.getBlockPos().getZ()+.5);
  boolean gpu=LeviathanGpuCache.enabled();
  var mc=Minecraft.getInstance();var quality=LeviathanRenderPolicy.quality();
  distance=LeviathanRenderPolicy.screenDistance(distance,mc.getWindow().getHeight(),mc.options.fov().get());
  var state=LODS.computeIfAbsent(e,k->new LodState());
  if(state.quality!=quality){state.exterior=-1;state.interior=-1;state.quality=quality;}
  int lod=LeviathanRenderPolicy.stable(state.exterior,LeviathanRenderPolicy.exterior(distance,quality),LeviathanRenderPolicy.exterior(distance*.81,quality),LeviathanRenderPolicy.exterior(distance*1.21,quality));
  state.exterior=lod;
  String chosen=inspection(e.visualOwner());
  String key=section+"_"+lod;
  var mesh=mesh(key);if(mesh==null)return;
  LeviathanGraphicalSmoke.drawn(e.visualOwner(),section);LeviathanTerrainSmoke.observe(e.visualOwner());
  var animation=animation(e,partial);
  boolean maintenance=LeviathanTerrainSmoke.visualMaintenance(e)||animation.cover>0;boolean cut=chosen.equals("all")||chosen.equals(section)||maintenance;
  var remainder=LeviathanTerrainRenderer.remaining(e,key,mesh.source(),chosen.isEmpty()&&!maintenance);
  if(remainder!=null){mesh=REMAINING.computeIfAbsent(remainder,LeviathanMeshRenderer::batch);gpu=false;}

  // A live relief valve must remain visible in both original and terrain renderer
  // modes. Keep it outside the static-terrain early return.
  if("lp_b".equals(section)||"hp_ip".equals(section))LeviathanReliefValveVisual.render(e,partial,stack,buffers,light,overlay);
  // No BER submission when all visible closed geometry is already in terrain.
  if(!cut&&mesh.closed().isEmpty())return;
  stack.pushPose();stack.translate(.5,.5,.5);
  float orient=switch(e.facing()){case EAST->0;case SOUTH->-90;case WEST->180;default->90;};
  stack.mulPose(Axis.YP.rotationDegrees(orient));stack.translate(-e.visualAnchorX()-.5,-5.5,-5.5);
  double angle=animation.phase*360;
  state.sweep=LeviathanRenderPolicy.swept(state.sweep,LeviathanTerrainSmoke.visualRpm(e),quality,maintenance);
  boolean all=chosen.equals("all"),compat=!gpu;
  if(state.all!=all||state.compat!=compat)state.interior=-1;
  state.all=all;state.compat=compat;
  int innerLod=cut?Math.max(lod,LeviathanRenderPolicy.stable(state.interior,LeviathanRenderPolicy.interior(distance,all,compat,quality),LeviathanRenderPolicy.interior(distance*.81,all,compat,quality),LeviathanRenderPolicy.interior(distance*1.21,all,compat,quality))):lod;
  state.interior=innerLod;
  String innerKey=section+"_"+innerLod;
  Section inner=cut&&innerLod!=lod?mesh(innerKey):null;
  try{
   if(gpu){
    try{TYPE.setupRenderState();try{renderBatches(key,mesh,cut,maintenance,animation,angle,state.sweep,stack,null,light,overlay,true,null,inner!=null?0:-1);if(inner!=null)renderBatches(innerKey,inner,cut,maintenance,animation,angle,state.sweep,stack,null,light,overlay,true,null,1);return;}finally{TYPE.clearRenderState();}}
    catch(RuntimeException ex){LeviathanGpuCache.fail(ex);}
   }
   try(var oculus=LeviathanOculusCache.open(TYPE)){
    renderBatches(key,mesh,cut,maintenance,animation,angle,state.sweep,stack,buffers,light,overlay,false,oculus,inner!=null?0:-1);
    if(inner!=null)renderBatches(innerKey,inner,cut,maintenance,animation,angle,state.sweep,stack,buffers,light,overlay,false,oculus,1);
   }
  }finally{stack.popPose();}
 }
 private static void renderBatches(String key,Section mesh,boolean cut,boolean maintenance,Clock animation,double angle,boolean sweep,PoseStack stack,MultiBufferSource buffers,int light,int overlay,boolean gpu,LeviathanOculusCache.Scope oculus,int filter){
  VertexConsumer consumer=null;
  for(var batch:cut?mesh.batches():mesh.closed()){
   int visibility=batch.id()&3,transform=(batch.id()>>2)&3;
   if(!LeviathanRenderPolicy.renderVariant(batch.id(),sweep)||!LeviathanRenderPolicy.visible(batch.id(),cut,maintenance)||batch.quads()==0||filter==0&&visibility==1||filter==1&&visibility!=1)continue;
   stack.pushPose();
   try{
    if(visibility==2&&maintenance)stack.translate(0,1.5*animation.cover,0);
    if(transform==1){stack.translate(0,5.5,5.5);stack.mulPose(Axis.XP.rotationDegrees((float)angle));stack.translate(0,-5.5,-5.5);}
    if(transform==2)stack.translate(0,0,.22*animation.opening);
    if(gpu)LeviathanGpuCache.draw(key,batch.id(),light,overlay,batch.quads(),stack.last(),builder->{
     for(var group:batch.groups())draw(null,builder,group,0,0);
    });
    else if(oculus==null||!oculus.draw(batch.groups(),batch.quads(),light,overlay,stack.last().pose(),builder->{
     for(var group:batch.groups())draw(null,builder,group,light,overlay);
    })){
     if(consumer==null)consumer=buffers.getBuffer(TYPE);
     boolean measure=PROFILE||LeviathanTerrainSmoke.enabled();
     long start=measure?System.nanoTime():0;
     for(var group:batch.groups())draw(stack.last(),consumer,group,light,overlay);
     if(measure){
      berBatches++;berNanos+=System.nanoTime()-start;
      if(transform==0&&!(visibility==2&&maintenance))berStatic+=batch.quads();else berAnimated+=batch.quads();
      if(PROFILE)profile(start,batch.quads());
     }
    }
   }finally{stack.popPose();}
  }
 }
 // Cache immutable local-space vertices; keep Oculus in charge of extended attributes.
 private static final boolean DISABLE_VERTEX_CACHE=Boolean.getBoolean("ied.leviathan.disableVertexCache");
 private static final Map<Group,float[]> VERTICES=new WeakHashMap<>();
 private static float[] vertices(Group group){
  return VERTICES.computeIfAbsent(group,g->{
   float[] a=g.data(),out=new float[a.length/15*32];
   int tile=g.material(),p=0;
   float u0=(tile%8*64+1.5f)/512,u1=(tile%8*64+62.5f)/512;
   float v0=(tile/8*64+1.5f)/256,v1=(tile/8*64+62.5f)/256;
   for(int i=0;i<a.length;i+=15)for(int j=0;j<4;j++){
    int k=i+j*3;
    out[p++]=a[k];out[p++]=a[k+1];out[p++]=a[k+2];
    out[p++]=(j==0||j==3)?u0:u1;out[p++]=j<2?v1:v0;
    out[p++]=a[i+12];out[p++]=a[i+13];out[p++]=a[i+14];
   }
   return out;
  });
 }
 private static void draw(PoseStack.Pose pose,VertexConsumer consumer,Group group,int light,int overlay){
  if(pose!=null&&!DISABLE_VERTEX_CACHE){
   float[] a=vertices(group);var m=pose.pose();var n=pose.normal();
   for(int i=0;i<a.length;i+=32){
    float x=a[i+5],y=a[i+6],z=a[i+7];
    float nx=n.m00()*x+n.m10()*y+n.m20()*z,ny=n.m01()*x+n.m11()*y+n.m21()*z,nz=n.m02()*x+n.m12()*y+n.m22()*z;
    for(int j=i;j<i+32;j+=8){
     x=a[j];y=a[j+1];z=a[j+2];
     consumer.vertex(m.m00()*x+m.m10()*y+m.m20()*z+m.m30(),m.m01()*x+m.m11()*y+m.m21()*z+m.m31(),m.m02()*x+m.m12()*y+m.m22()*z+m.m32(),1,1,1,1,a[j+3],a[j+4],overlay,light,nx,ny,nz);
    }
   }
   return;
  }
  int tile=group.material();float u0=(tile%8*64+1.5f)/512,u1=(tile%8*64+62.5f)/512;
  float v0=(tile/8*64+1.5f)/256,v1=(tile/8*64+62.5f)/256;
  var a=group.data();
  var matrix=pose==null?null:pose.pose();var normal=pose==null?null:pose.normal();
  for(int i=0;i<a.length;i+=15){
   float nx=a[i+12],ny=a[i+13],nz=a[i+14];
   if(normal!=null){float x=nx,y=ny,z=nz;nx=normal.m00()*x+normal.m10()*y+normal.m20()*z;ny=normal.m01()*x+normal.m11()*y+normal.m21()*z;nz=normal.m02()*x+normal.m12()*y+normal.m22()*z;}
   for(int j=0;j<4;j++){
    int k=i+j*3;float u=(j==0||j==3)?u0:u1,v=j<2?v1:v0;
    float x=a[k],y=a[k+1],z=a[k+2];
    if(matrix!=null){float xx=x,yy=y,zz=z;x=matrix.m00()*xx+matrix.m10()*yy+matrix.m20()*zz+matrix.m30();y=matrix.m01()*xx+matrix.m11()*yy+matrix.m21()*zz+matrix.m31();z=matrix.m02()*xx+matrix.m12()*yy+matrix.m22()*zz+matrix.m32();}
    consumer.vertex(x,y,z,1,1,1,1,u,v,overlay,light,nx,ny,nz);
   }
  }
 }
 @Override public boolean shouldRenderOffScreen(LeviathanPartEntity e){return e.visualFormed()&&section(e)!=null;}
 @Override public int getViewDistance(){return 144;}
}
