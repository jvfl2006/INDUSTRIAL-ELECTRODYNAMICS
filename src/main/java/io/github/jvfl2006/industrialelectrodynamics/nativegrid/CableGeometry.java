package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import java.util.HashSet;
import java.util.Set;

/** Geometry is a persistent logical cable entity, not a Minecraft/Power Grid entity.
 * Small-sag parabolic approximation; the same curve supplies length, rendering and chunk coverage. */
public record CableGeometry(Point a, Point b, double sag) {
    public record Point(double x,double y,double z) {
        public Point {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                ||Math.abs(x)>30_000_016||Math.abs(z)>30_000_016||Math.abs(y)>4096)
                throw new IllegalArgumentException("Invalid cable coordinate");
        }
        public double distance(Point p){return Math.sqrt(Math.pow(x-p.x,2)+Math.pow(y-p.y,2)+Math.pow(z-p.z,2));}
    }
    public CableGeometry {
        if(a==null||b==null||a.distance(b)<.01||!Double.isFinite(sag)||sag<0||sag>Math.hypot(b.x-a.x,b.z-a.z)*.25)
            throw new IllegalArgumentException("Invalid cable curve");
    }
    public static CableGeometry between(Point a,Point b){
        return new CableGeometry(a,b,Math.hypot(b.x-a.x,b.z-a.z)*.03);
    }
    public Point point(double t){
        if(!Double.isFinite(t)||t<0||t>1)throw new IllegalArgumentException("Curve parameter");
        return new Point(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t-4*sag*t*(1-t),a.z+(b.z-a.z)*t);
    }
    private double speed(double t){
        double dx=b.x-a.x,dy=b.y-a.y-4*sag+8*sag*t,dz=b.z-a.z;
        return Math.sqrt(dx*dx+dy*dy+dz*dz);
    }
    public double length(){
        double sum=speed(0)+speed(1);for(int i=1;i<32;i++)sum+=(i%2==0?2:4)*speed(i/32.0);
        return sum/96;
    }
    public static long chunkKey(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    public static int chunk(double v){return (int)Math.floor(v/16);}
    /** Conservative horizontal bounds, including a small thickness margin, never loads chunks. */
    public Set<Long> chunks(){
        int x0=chunk(Math.min(a.x,b.x)-.25),x1=chunk(Math.max(a.x,b.x)+.25);
        int z0=chunk(Math.min(a.z,b.z)-.25),z1=chunk(Math.max(a.z,b.z)+.25);
        if((long)(x1-x0+1)*(z1-z0+1)>256)throw new IllegalArgumentException("Cable span too large");
        var out=new HashSet<Long>();
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)out.add(chunkKey(x,z));
        return Set.copyOf(out);
    }
}
