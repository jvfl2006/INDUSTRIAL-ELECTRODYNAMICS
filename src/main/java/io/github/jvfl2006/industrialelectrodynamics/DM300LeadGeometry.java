package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.world.phys.Vec3;
import java.util.Arrays;

/** Flexible sagged lead, with a bounded path and an actual volumetric cross-section. */
final class DM300LeadGeometry {
    static final double MAX_REACH=8;
    static final double LEAD_RADIUS=.015;
    private DM300LeadGeometry(){}
    static boolean reachable(Vec3 origin,Vec3 target){return origin!=null&&target!=null&&origin.distanceToSqr(target)<=MAX_REACH*MAX_REACH;}
    static ArcVolumeGeometry.Path cable(Vec3 a,Vec3 b){
        double length=a.distanceTo(b);
        int n=Math.max(8,Math.min(48,(int)Math.ceil(length*9)));
        double sag=Math.min(.75,.12+length*.17)*Math.max(.08,1-length/MAX_REACH);
        Vec3[] points=new Vec3[n+1];double[] scales=new double[n+1];Arrays.fill(scales,1);
        for(int j=0;j<=n;j++){double t=j/(double)n;points[j]=a.lerp(b,t).add(0,-4*sag*t*(1-t),0);}
        return ArcVolumeGeometry.path(points,scales);
    }
    static ArcVolumeGeometry.Path section(Vec3 a,Vec3 b,double first,double last){
        return ArcVolumeGeometry.path(new Vec3[]{a,b},new double[]{first,last});
    }
}
