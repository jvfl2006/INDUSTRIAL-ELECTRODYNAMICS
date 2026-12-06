package io.github.jvfl2006.industrialelectrodynamics.visual;

import java.util.Optional;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Ray intersects the rendered segment faces, not the entity's broad-phase box.
 * Geometry uses the same near mesh and cross vectors as the renderer. */
public final class CableRaycast {
    private CableRaycast(){}
    public record Hit(Vec3 point,double fraction){}
    public static Optional<Hit> pick(CableVisual visual,Vec3 eye,Vec3 end,boolean simple){
        return pick(visual,visual.mesh(.5),eye,end,simple);
    }
    public static Optional<Hit> pick(CableVisual visual,CableVisual.Mesh mesh,Vec3 eye,Vec3 end,boolean simple){
        Vec3 ray=end.subtract(eye);if(ray.lengthSqr()<1e-14)return Optional.empty();
        double best=Double.POSITIVE_INFINITY;
        for(var column:mesh.columns().values())for(var s:column){
            var bounds=new AABB(s.a(),s.b()).inflate(visual.thickness());
            if(!bounds.contains(eye)&&bounds.clip(eye,end).isEmpty())continue;
            var u=visual.cross1(s,mesh);var v=visual.cross2(s,mesh);
            if(simple){
                for(var d:new Vec3[]{u,v})best=Math.min(best,quad(eye,ray,s.a().add(d),s.a().subtract(d),s.b().add(d),s.b().subtract(d)));
            }else{
                Vec3[] corners={u,v,u.scale(-1),v.scale(-1)};
                for(int i=0;i<4;i++){
                    var c=corners[i];var d=corners[(i+1)%4];
                    best=Math.min(best,quad(eye,ray,s.a().add(c),s.a().add(d),s.b().add(c),s.b().add(d)));
                }
                for(var q:new Vec3[]{s.a(),s.b()})
                    best=Math.min(best,quad(eye,ray,q.add(u),q.add(v),q.subtract(v),q.subtract(u)));
            }
        }
        return Double.isFinite(best)?Optional.of(new Hit(eye.add(ray.scale(best)),best)):Optional.empty();
    }
    private static double quad(Vec3 eye,Vec3 ray,Vec3 a,Vec3 b,Vec3 c,Vec3 d){
        return Math.min(triangle(eye,ray,a,b,d),triangle(eye,ray,a,d,c));
    }
    // Double-sided Moller-Trumbore, segment fraction constrained to [0,1].
    private static double triangle(Vec3 eye,Vec3 ray,Vec3 a,Vec3 b,Vec3 c){
        Vec3 e1=b.subtract(a),e2=c.subtract(a),h=ray.cross(e2);double det=e1.dot(h);
        if(Math.abs(det)<1e-12)return Double.POSITIVE_INFINITY;
        double inv=1/det;Vec3 s=eye.subtract(a);double u=inv*s.dot(h);
        if(u< -1e-9||u>1+1e-9)return Double.POSITIVE_INFINITY;
        Vec3 q=s.cross(e1);double v=inv*ray.dot(q);
        if(v< -1e-9||u+v>1+1e-9)return Double.POSITIVE_INFINITY;
        double t=inv*e2.dot(q);return t>=0&&t<=1?t:Double.POSITIVE_INFINITY;
    }
}
