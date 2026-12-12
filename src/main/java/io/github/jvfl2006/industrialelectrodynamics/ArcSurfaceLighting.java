package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;
/** Local surface illumination, not billboards or temporary light blocks.
 * Bounded client-only collision/occlusion sampling, with a depth-tested
 * additive pass on actual surfaces. No chunk requests or shader source edits.
 * This is reflected light approximation, not a vanilla light-engine mutation. */
final class ArcSurfaceLighting{
 static final int MAX_LIGHTS=4,MAX_FACES=640,MAX_BLOCKS=6500,MAX_RAYS=1400;
 private static final double OFFSET=.002;
 record Light(long key,Vec3 a,Vec3 b,double joules,double fade){}
 record Patch(long key,Vec3[] corners,double[] weights){}
 private static List<Patch> cached=List.of();
 private static long lastTick=Long.MIN_VALUE;
 private static boolean lastEnhanced;
 private ArcSurfaceLighting(){}
 static void clear(){cached=List.of();lastTick=Long.MIN_VALUE;}
 static double strength(double j){return !Double.isFinite(j)||j<=0?0:Math.max(0,Math.min(1,Math.log10(1+j)/4));}
 static double radius(double j,boolean enhanced){return (enhanced?2.2:1.4)+(enhanced?4.8:2.6)*strength(j);}
 static Vec3 closest(Vec3 a,Vec3 b,Vec3 p){Vec3 d=b.subtract(a);return d.lengthSqr()<1e-12?a:a.add(d.scale(Math.max(0,Math.min(1,p.subtract(a).dot(d)/d.lengthSqr()))));}
 static double weight(Vec3 a,Vec3 b,Vec3 p,Vec3 normal,double j,boolean enhanced){
  Vec3 ray=closest(a,b,p).subtract(p);double dist=ray.length(),r=radius(j,enhanced);
  if(dist>=r||dist<1e-6)return 0;double cosine=Math.max(0,normal.dot(ray.scale(1/dist)));
  double fall=Math.max(0,1-dist/r);return strength(j)*cosine*fall*fall/(1+.20*dist*dist);
 }
 private static boolean visible(ClientLevel level,Entity player,Vec3 origin,Vec3 end){
  if(origin.distanceToSqr(end)<1e-8)return true;
  return level.clip(new ClipContext(origin,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player)).getType()==HitResult.Type.MISS;
 }
 static void render(ClientLevel level,Entity player,MultiBufferSource.BufferSource buffers,PoseStack.Pose pose,Vec3 camera,long tick,List<Light> lights,boolean enhanced){
  if(player==null||lights.isEmpty()){clear();return;}
  var active=new HashMap<Long,Light>();
  for(var l:lights)active.put(l.key(),l);
  if(tick!=lastTick||enhanced!=lastEnhanced){
   lastTick=tick;lastEnhanced=enhanced;cached=sample(level,player,camera,lights,enhanced);
  }
  if(cached.isEmpty())return;
  VertexConsumer v=buffers.getBuffer(ArcRenderType.SURFACE);
  for(var patch:cached){
   Light light=active.get(patch.key());if(light==null||light.fade()<=0)continue;
   double pulse=.94+.06*Math.sin((tick%100000)*2.1+light.key()%31);
   for(int i=0;i<4;i++){
    Vec3 p=patch.corners()[i].subtract(camera);
    int alpha=(int)Math.round(Math.min(135,patch.weights()[i]*(enhanced?150:100)*light.fade()*pulse));
    v.vertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z).color(155,186,255,Math.max(0,alpha)).endVertex();
   }
  }
  buffers.endBatch(ArcRenderType.SURFACE);
 }
 private static List<Patch> sample(ClientLevel level,Entity player,Vec3 camera,List<Light> lights,boolean enhanced){
  var result=new ArrayList<Patch>();
  int blocks=0,rays=0;
  var ranked=lights.stream().filter(l->l.joules()>1&&closest(l.a(),l.b(),camera).distanceToSqr(camera)<576)
   .sorted(Comparator.comparingDouble(l->closest(l.a(),l.b(),camera).distanceToSqr(camera)/(.1+strength(l.joules())))).limit(MAX_LIGHTS).toList();
  for(var l:ranked){
   double radius=radius(l.joules(),enhanced);int before=result.size();
   BlockPos lo=BlockPos.containing(Math.min(l.a().x,l.b().x)-radius,Math.min(l.a().y,l.b().y)-radius,Math.min(l.a().z,l.b().z)-radius);
   BlockPos hi=BlockPos.containing(Math.max(l.a().x,l.b().x)+radius,Math.max(l.a().y,l.b().y)+radius,Math.max(l.a().z,l.b().z)+radius);
   var nearby=new ArrayList<BlockPos>();
   for(var p:BlockPos.betweenClosed(lo,hi)){
    if(++blocks>MAX_BLOCKS)break;
    if(closest(l.a(),l.b(),p.getCenter()).distanceToSqr(p.getCenter())>Math.pow(radius+.87,2)||!level.hasChunkAt(p))continue;
    var s=level.getBlockState(p);
    // Only solid-render surfaces or native equipment with explicit geometry.
    // Do not paint air, plants, water, glass or invisible collision geometry.
    if(!s.isAir()&&(s.isSolidRender(level,p)||s.getBlock() instanceof IedDeviceBlock))nearby.add(p.immutable());
   }
   nearby.sort(Comparator.comparingDouble(p->closest(l.a(),l.b(),p.getCenter()).distanceToSqr(p.getCenter())));
   for(var p:nearby){
    if(result.size()>=MAX_FACES||result.size()-before>=MAX_FACES/MAX_LIGHTS||rays>=MAX_RAYS)break;
    var state=level.getBlockState(p);var boxes=state.getShape(level,p).toAabbs();if(boxes.size()>24)continue;
    for(var box:boxes){
     if(result.size()>=MAX_FACES||result.size()-before>=MAX_FACES/MAX_LIGHTS||rays>=MAX_RAYS)break;
     AABB b=box.move(p);
     for(int face=0;face<6;face++){
      if(result.size()>=MAX_FACES||result.size()-before>=MAX_FACES/MAX_LIGHTS||rays>=MAX_RAYS)break;
      Vec3 n=normal(face),center=facePoint(b,face,.5,.5).add(n.scale(OFFSET));
      if(weight(l.a(),l.b(),center,n,l.joules(),enhanced)<.006)continue;
      Vec3 source=closest(l.a(),l.b(),center);
      // A face covered by a neighbor or another opaque part cannot receive light.
      rays++;if(!visible(level,player,source,center))continue;
      int div=enhanced?2:1;
      for(int u=0;u<div;u++)for(int w=0;w<div;w++){
       if(result.size()>=MAX_FACES||result.size()-before>=MAX_FACES/MAX_LIGHTS||rays>=MAX_RAYS)continue;
       double u0=(double)u/div,u1=(double)(u+1)/div,v0=(double)w/div,v1=(double)(w+1)/div;
       Vec3[] corners={facePoint(b,face,u0,v0),facePoint(b,face,u1,v0),facePoint(b,face,u1,v1),facePoint(b,face,u0,v1)};
       double[] weights=new double[4];double total=0;
       for(int i=0;i<4;i++){corners[i]=corners[i].add(n.scale(OFFSET));weights[i]=weight(l.a(),l.b(),corners[i],n,l.joules(),enhanced);total+=weights[i];}
       if(total>.008)result.add(new Patch(l.key(),corners,weights));
      }
     }
    }
   }
   if(blocks>=MAX_BLOCKS||rays>=MAX_RAYS||result.size()>=MAX_FACES)break;
  }
  return List.copyOf(result);
 }
 private static Vec3 normal(int f){return switch(f){case 0->new Vec3(-1,0,0);case 1->new Vec3(1,0,0);case 2->new Vec3(0,-1,0);case 3->new Vec3(0,1,0);case 4->new Vec3(0,0,-1);default->new Vec3(0,0,1);};}
 private static double lerp(double a,double b,double t){return a+(b-a)*t;}
 private static Vec3 facePoint(AABB b,int f,double u,double v){
  return switch(f){
   case 0->new Vec3(b.minX,lerp(b.minY,b.maxY,v),lerp(b.minZ,b.maxZ,u));
   case 1->new Vec3(b.maxX,lerp(b.minY,b.maxY,u),lerp(b.minZ,b.maxZ,v));
   case 2->new Vec3(lerp(b.minX,b.maxX,u),b.minY,lerp(b.minZ,b.maxZ,v));
   case 3->new Vec3(lerp(b.minX,b.maxX,v),b.maxY,lerp(b.minZ,b.maxZ,u));
   case 4->new Vec3(lerp(b.minX,b.maxX,v),lerp(b.minY,b.maxY,u),b.minZ);
   default->new Vec3(lerp(b.minX,b.maxX,u),lerp(b.minY,b.maxY,v),b.maxZ);
  };
 }
}
