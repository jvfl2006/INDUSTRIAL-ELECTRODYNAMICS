package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.world.phys.Vec3;

/** Geometry-only enhanced presentation. Anchored, continuous deterministic
 * fractal filaments; off-channel branches are visual only, not electrical paths. */
final class CinematicArcGeometry {
    record Filament(ArcVolumeGeometry.Path path,double scale,boolean leader){}
    record Scene(ArcVolumeGeometry.Path main,List<Filament> filaments,double energy,int segments){}
    private CinematicArcGeometry(){}
    static double energy(double joules){return Double.isFinite(joules)&&joules>0?Math.min(1,Math.log10(1+joules)/6.0):0;}
    static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
    static double random(long seed,int index,int axis,long epoch){
        long x=seed^(0x9E3779B97F4A7C15L*(index+1L))^(0xD1B54A32D192ED03L*(axis+1L))^(0x94D049BB133111EBL*epoch);
        x=(x^(x>>>30))*0xBF58476D1CE4E5B9L;x=(x^(x>>>27))*0x94D049BB133111EBL;x^=x>>>31;
        return (x>>>11)*0x1.0p-53*2-1;
    }
    static double wave(long seed,int index,int axis,double time){
        long epoch=(long)Math.floor(time);double u=time-epoch;u=u*u*(3-2*u);
        return random(seed,index,axis,epoch)*(1-u)+random(seed,index,axis,epoch+1)*u;
    }
    static Vec3 perpendicular(Vec3 d){return d.cross(Math.abs(d.y)<.85?new Vec3(0,1,0):new Vec3(1,0,0)).normalize();}
    static int tier(double distance){return distance<18?3:distance<38?2:1;}
    static Scene build(Vec3 a,Vec3 b,long seed,double time,double joules,int tier){
        double len=a.distanceTo(b);if(!Double.isFinite(len)||len<.015||len>8.001)throw new IllegalArgumentException("arc length");
        tier=Math.max(1,Math.min(3,tier));
        double energy=energy(joules);Vec3 axis=b.subtract(a).normalize(),n=perpendicular(axis),m=axis.cross(n).normalize();
        int segments=Math.max(8,Math.min(tier==3?72:tier==2?40:18,(int)Math.ceil(len*(tier==3?20:tier==2?12:6))));
        double speed=.90+.48*energy,phase=time*speed;
        double spread=Math.min(len*.19,.05+.32*energy);
        Vec3[] p=new Vec3[segments+1];double[] scales=new double[p.length];p[0]=a;p[segments]=b;
        for(int i=0;i<=segments;i++){
            double u=i/(double)segments,env=Math.pow(Math.sin(Math.PI*u),.72);
            scales[i]=.77+.23*Math.sin(Math.PI*u)+.16*wave(seed,i,8,phase);
            if(i==0||i==segments)continue;
            double coarseX=wave(seed,i/7,0,phase*.65),coarseY=wave(seed,i/7,1,phase*.65);
            double fineX=wave(seed,i,2,phase*1.4),fineY=wave(seed,i,3,phase*1.4);
            p[i]=a.lerp(b,u).add(n.scale((coarseX*.64+fineX*.36)*spread*env)).add(m.scale((coarseY*.64+fineY*.36)*spread*env));
        }
        List<Filament> forks=new ArrayList<>();
        // Secondary current filaments converge at the same physical endpoints.
        int strands=tier==3&&energy>.28?2:tier>=2&&energy>.50?1:0;
        for(int strand=0;strand<strands;strand++){
            Vec3[] q=new Vec3[p.length];double[] r=new double[p.length];q[0]=a;q[segments]=b;
            for(int i=0;i<=segments;i++){
                double u=i/(double)segments,env=Math.sin(Math.PI*u),angle=u*Math.PI*(3+strand)+phase*.62+strand*2.1;
                r[i]=.50+.10*wave(seed+strand,i,9,phase);
                if(i>0&&i<segments){double amp=spread*(.32+.30*energy)*env;
                    q[i]=p[i].add(n.scale(Math.cos(angle)*amp)).add(m.scale(Math.sin(angle)*amp));}
            }
            forks.add(new Filament(ArcVolumeGeometry.path(q,r),.62,true));
        }
        int branchCount=energy<.11?0:Math.min(tier==3?12:tier==2?7:3,Math.max(1,(int)(segments*(.08+.10*energy))));
        for(int j=0;j<branchCount;j++){
            int k=Math.max(1,Math.min(segments-1,(j+1)*segments/(branchCount+1)));
            double length=Math.min(len*.26,.15+.83*energy)*(.48+.52*(random(seed,j,4,0)+1)/2);
            double angle=Math.PI*random(seed,j,5,0)+.4*wave(seed,j,6,phase);
            Vec3 side=n.scale(Math.cos(angle)).add(m.scale(Math.sin(angle)));
            Vec3 end=p[k].add(side.scale(length)).add(axis.scale(length*(.18+.33*random(seed,j,7,0))));
            int count=tier==3?8:tier==2?5:3;
            Vec3[] q=new Vec3[count+1];double[] r=new double[q.length];q[0]=p[k];q[count]=end;
            for(int i=0;i<=count;i++){
                double u=i/(double)count;r[i]=.045+.75*Math.pow(1-u,1.25);
                if(i>0&&i<count)q[i]=q[0].lerp(end,u).add(n.scale(wave(seed+j*139L,i,10,phase)*length*.13*Math.sin(Math.PI*u))).add(m.scale(wave(seed+j*139L,i,11,phase)*length*.10*Math.sin(Math.PI*u)));
            }
            forks.add(new Filament(ArcVolumeGeometry.path(q,r),.46,false));
            if(tier==3&&energy>.43&&j%2==0){
                Vec3 root=q[count/2],tip=root.add(side.scale(length*.27)).add(axis.scale(length*.23));
                Vec3 middle=root.lerp(tip,.5).add(m.scale(length*.10*wave(seed,j,12,phase)));
                forks.add(new Filament(ArcVolumeGeometry.path(new Vec3[]{root,middle,tip},new double[]{.35,.18,.025}),.32,false));
            }
        }
        return new Scene(ArcVolumeGeometry.path(p,scales),List.copyOf(forks),energy,segments);
    }
    static double pulse(long seed,double time,double energy){
        // Continuous sub-tick modulation, no full-screen strobe.
        return .82+.12*Math.sin(time*3.1+seed%19)+.06*wave(seed,1,17,time*1.4)*energy;
    }
}
