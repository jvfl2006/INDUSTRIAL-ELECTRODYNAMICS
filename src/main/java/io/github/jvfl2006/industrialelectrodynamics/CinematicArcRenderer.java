package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Routes genuine world geometry through the shader pack's emissive beacon
 * material. Complementary r5.10.1 amplifies this material before bloom/fog.
 * No manual GL state or framebuffer, no shader source injection or world lights. */
final class CinematicArcRenderer {
    private static final ResourceLocation WHITE=new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"textures/effects/arc_white.png");
    private static final ResourceLocation AURA=new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"textures/effects/arc_aura.png");
    private static final RenderType BEAM=RenderType.beaconBeam(WHITE,true);
    private static final RenderType SOFT=RenderType.beaconBeam(AURA,true);
    static final int MAX_VERTICES=360000;
    private int vertices;
    record Arc(Vec3 a,Vec3 b,long seed,double time,double age,double joules,double fade,double distance){}
    record Corona(Vec3 pos,long seed,double intensity,double age){}
    private record Draw(Arc arc,CinematicArcGeometry.Scene scene,double radius,double fade){}
    private CinematicArcRenderer(){}
    static int render(MultiBufferSource.BufferSource buffers,PoseStack.Pose pose,Vec3 cam,List<Arc> arcs,List<Corona> coronas,boolean sparks){
        var renderer=new CinematicArcRenderer();var draws=new ArrayList<Draw>();
        arcs.sort(Comparator.comparingDouble(a->a.distance()/(.35+CinematicArcGeometry.energy(a.joules()))));
        for(Arc a:arcs){
            if(a.distance()>64||a.fade()<=0)continue;
            int tier=CinematicArcGeometry.tier(a.distance());
            // Preserve nearby detail, cap distant simultaneous discharge cost.
            if(draws.size()>24)tier=Math.min(tier,1);
            var scene=CinematicArcGeometry.build(a.a(),a.b(),a.seed(),a.time(),a.joules(),tier);
            double energy=scene.energy(),radius=(.009+.033*energy)*CinematicArcGeometry.pulse(a.seed(),a.time(),energy);
            double fade=a.fade()*(.88+.12*CinematicArcGeometry.pulse(a.seed(),a.time(),energy));
            draws.add(new Draw(a,scene,radius,fade));
            if(draws.size()>=64)break;
        }
        // Geometry stays at its true location: shader fog, depth and bloom
        // apply to the same coordinates as the ordinary arc.
        var beam=buffers.getBuffer(BEAM);
        for(Draw d:draws){
            var s=d.scene();double e=s.energy();int opacity=alpha(255,d.fade());
            renderer.tube(beam,pose,cam,s.main(),d.radius()*.46,255,252,245,opacity);
            renderer.tube(beam,pose,cam,s.main(),d.radius(),205,229,255,alpha(172,d.fade()));
            for(var f:s.filaments()){
                renderer.tube(beam,pose,cam,f.path(),d.radius()*f.scale(),f.leader()?221:163,f.leader()?239:171,255,alpha(f.leader()?200:172,d.fade()));
            }
            if(sparks&&e>.12)renderer.motes(beam,pose,cam,d);
        }
        buffers.endBatch(BEAM);
        var soft=buffers.getBuffer(SOFT);
        for(Draw d:draws){
            var s=d.scene();double e=s.energy();
            renderer.halo(soft,pose,cam,s.main(),d.radius()*(4.2+2.6*e),91,109,255,alpha(100,d.fade()));
            renderer.halo(soft,pose,cam,s.main(),d.radius()*2.6,160,187,255,alpha(150,d.fade()));
            for(var f:s.filaments())renderer.halo(soft,pose,cam,f.path(),d.radius()*f.scale()*3.1,117,113,255,alpha(70,d.fade()));
            // Contact luminosity follows the actual channel tangent; no circular endpoint sprites.
            Vec3[] pts=s.main().centers();int k=Math.min(3,pts.length-1);
            for(int side=0;side<2;side++){
                int i=side==0?0:pts.length-1,j=side==0?k:pts.length-1-k;
                Vec3 root=pts[i],tip=root.lerp(pts[j],.65);
                var contact=ArcVolumeGeometry.path(new Vec3[]{root,root.lerp(tip,.36),tip},new double[]{.70,1,.12});
                renderer.halo(soft,pose,cam,contact,d.radius()*2.2,176,207,255,alpha(120,d.fade()));
            }
        }
        if(sparks)for(Corona c:coronas){
            double fade=Math.max(0,1-c.age()/8);
            if(c.pos().distanceToSqr(cam)>1024||fade<=0)continue;
            // Corona uses short violet filaments rather than spherical billboards.
            for(int i=0;i<4;i++){
                Vec3 dir=new Vec3(CinematicArcGeometry.random(c.seed(),i,31,0),CinematicArcGeometry.random(c.seed(),i,32,0),CinematicArcGeometry.random(c.seed(),i,33,0)).normalize();
                if(dir.lengthSqr()<1e-9)continue;
                var path=ArcVolumeGeometry.path(new Vec3[]{c.pos(),c.pos().add(dir.scale(.025+.065*c.intensity()))},new double[]{.8,.05});
                renderer.halo(soft,pose,cam,path,.009+.012*c.intensity(),149,91,255,alpha(105,c.intensity()*fade));
            }
        }
        buffers.endBatch(SOFT);
        return draws.size();
    }
    private static int alpha(int n,double fade){return (int)Math.round(CinematicArcGeometry.clamp(n*fade,0,255));}
    private boolean reserve(int count){if(vertices+count>MAX_VERTICES)return false;vertices+=count;return true;}
    private void tube(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,ArcVolumeGeometry.Path p,double radius,int r,int g,int b,int a){
        int count=(p.centers().length-1)*ArcVolumeGeometry.SIDES*4;if(a<1||!reserve(count))return;
        for(int i=0;i<p.centers().length-1;i++)for(int side=0;side<ArcVolumeGeometry.SIDES;side++){
            int next=(side+1)%ArcVolumeGeometry.SIDES;
            vertex(v,pose,cam,ArcVolumeGeometry.vertex(p,i,side,radius),p.rings()[i][side],r,g,b,a,0,0);
            vertex(v,pose,cam,ArcVolumeGeometry.vertex(p,i,next,radius),p.rings()[i][next],r,g,b,a,1,0);
            vertex(v,pose,cam,ArcVolumeGeometry.vertex(p,i+1,next,radius),p.rings()[i+1][next],r,g,b,a,1,1);
            vertex(v,pose,cam,ArcVolumeGeometry.vertex(p,i+1,side,radius),p.rings()[i+1][side],r,g,b,a,0,1);
        }
    }
    private void halo(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,ArcVolumeGeometry.Path p,double radius,int r,int g,int b,int a){
        if(a<1||!reserve((p.centers().length-1)*4))return;
        for(int i=0;i<p.centers().length-1;i++){
            Vec3 x=p.centers()[i],y=p.centers()[i+1],axis=y.subtract(x).normalize(),view=cam.subtract(x.lerp(y,.5)).normalize();
            Vec3 side=axis.cross(view);if(side.lengthSqr()<1e-9)side=CinematicArcGeometry.perpendicular(axis);else side=side.normalize();
            Vec3 n=view.lengthSqr()<1e-9?new Vec3(0,1,0):view;
            Vec3 dx=side.scale(radius*p.radiusScale()[i]),dy=side.scale(radius*p.radiusScale()[i+1]);
            vertex(v,pose,cam,x.subtract(dx),n,r,g,b,a,0,.5f);
            vertex(v,pose,cam,x.add(dx),n,r,g,b,a,1,.5f);
            vertex(v,pose,cam,y.add(dy),n,r,g,b,a,1,.5f);
            vertex(v,pose,cam,y.subtract(dy),n,r,g,b,a,0,.5f);
        }
    }
    private void billboard(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,Vec3 p,double radius,int r,int g,int b,int a){
        if(a<1||!reserve(4))return;
        Vec3 n=cam.subtract(p).normalize();if(n.lengthSqr()<1e-9)n=new Vec3(0,0,1);
        Vec3 right=CinematicArcGeometry.perpendicular(n).scale(radius),up=n.cross(right).normalize().scale(radius);
        vertex(v,pose,cam,p.subtract(right).subtract(up),n,r,g,b,a,0,0);
        vertex(v,pose,cam,p.add(right).subtract(up),n,r,g,b,a,1,0);
        vertex(v,pose,cam,p.add(right).add(up),n,r,g,b,a,1,1);
        vertex(v,pose,cam,p.subtract(right).add(up),n,r,g,b,a,0,1);
    }
    private void motes(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,Draw d){
        var s=d.scene();var a=d.arc();if(a.distance()>32)return;
        int count=Math.min(32,Math.max(3,(int)(s.segments()*.45*s.energy())));
        Vec3[] p=s.main().centers();
        for(int j=0;j<count;j++){
            double offset=(CinematicArcGeometry.random(a.seed(),j,19,0)+1)*.5;
            double age=(a.time()*.46+offset)%1;int i=Math.min(p.length-1,(int)(offset*(p.length-1)));
            Vec3 n=new Vec3(CinematicArcGeometry.random(a.seed(),j,20,0),.4+CinematicArcGeometry.random(a.seed(),j,21,0),CinematicArcGeometry.random(a.seed(),j,22,0)).normalize();
            Vec3 x=p[i].add(n.scale(age*(.11+.44*s.energy()))).add(0,-age*age*.12,0);
            Vec3 y=x.subtract(n.scale(.025+.10*s.energy()*(1-age)));
            var path=ArcVolumeGeometry.path(new Vec3[]{x,y},new double[]{.25,1});
            tube(v,pose,cam,path,.003+.005*s.energy(),255,233,196,alpha(210,(1-age)*d.fade()));
        }
    }
    private static void vertex(VertexConsumer v,PoseStack.Pose pose,Vec3 cam,Vec3 world,Vec3 normal,int r,int g,int b,int a,float u,float texV){
        Vec3 p=world.subtract(cam);
        v.vertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z).color(r,g,b,a).uv(u,texV)
            .uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(),(float)normal.x,(float)normal.y,(float)normal.z).endVertex();
    }
}
