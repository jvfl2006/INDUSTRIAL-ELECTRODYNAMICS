package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.phys.Vec3;
import java.util.*;
/** Camera-independent world-space geometry. A transported six-sided ring at
 * each vertex avoids cracks between successive segments. No client GL state. */
final class ArcVolumeGeometry {
 static final int SIDES=6;
 static final double[] COS=new double[SIDES],SIN=new double[SIDES];
 static {for(int i=0;i<SIDES;i++){COS[i]=Math.cos(2*Math.PI*i/SIDES);SIN[i]=Math.sin(2*Math.PI*i/SIDES);}}
 record Path(Vec3[] centers,Vec3[][] rings,double[] radiusScale){}
 record Geometry(Path main,List<Path> branches){}
 private static Vec3 perpendicular(Vec3 t){
  Vec3 axis=Math.abs(t.y)<.85?new Vec3(0,1,0):new Vec3(1,0,0);
  return t.cross(axis).normalize();
 }
 private static Vec3 unit(Vec3 d,Vec3 fallback){return d.lengthSqr()<1e-12?fallback:d.normalize();}
 private static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
 private static double blend(double t){return t*t*(3-2*t);}
 /** Noise samples are deterministic per channel and epoch; interpolated rather
  * than regenerated per frame, so frame rate never changes topology. */
 private static double noise(long seed,int index,int axis,long epoch){
  long h=seed^(0x9E3779B97F4A7C15L*(index+1L))^(0xD1B54A32D192ED03L*(axis+1L))^(0x94D049BB133111EBL*epoch);
  h=(h^(h>>>30))*0xBF58476D1CE4E5B9L;h=(h^(h>>>27))*0x94D049BB133111EBL;h^=h>>>31;
  return ((h>>>11)*0x1.0p-53)*2-1;
 }
 private static double animated(long seed,int index,int axis,double time){
  long epoch=(long)Math.floor(time);double u=blend(time-epoch);
  return noise(seed,index,axis,epoch)*(1-u)+noise(seed,index,axis,epoch+1)*u;
 }
 static Geometry build(Vec3 a,Vec3 b,long seed,double time,double intensity,boolean detail){
  double len=a.distanceTo(b);
  if(!Double.isFinite(len)||len<.015||len>8.001)throw new IllegalArgumentException("arc length");
  intensity=clamp(intensity,0,1);
  int segments=Math.max(4,Math.min(detail?28:12,(int)Math.ceil(len*(detail?9:5))));
  Vec3 dir=b.subtract(a).normalize(),n=perpendicular(dir),m=dir.cross(n).normalize();
  double phase=time*.80,spread=Math.min(len*.13,.038+.14*intensity);
  Vec3[] points=new Vec3[segments+1];points[0]=a;points[segments]=b;
  for(int i=1;i<segments;i++){
   double t=i/(double)segments,env=Math.sin(Math.PI*t);
   double x=(animated(seed,i,0,phase)*.68+animated(seed,i/3,2,phase)*.32)*spread*env;
   double y=(animated(seed,i,1,phase)*.68+animated(seed,i/3,3,phase)*.32)*spread*env;
   points[i]=a.lerp(b,t).add(n.scale(x)).add(m.scale(y));
  }
  List<Path> forks=new ArrayList<>();
  if(detail&&intensity>.22&&segments>=7){
   int count=Math.min(3,Math.max(1,segments/8));
   for(int j=0;j<count;j++){
    int index=Math.max(2,Math.min(segments-2,(j+1)*segments/(count+1)));
    Vec3 start=points[index];double angle=noise(seed,j,4,0)*Math.PI+animated(seed,j,5,phase)*.45;
    Vec3 out=n.scale(Math.cos(angle)).add(m.scale(Math.sin(angle)));
    double length=Math.min(.48,len*.21)*(.6+.4*intensity);
    Vec3 end=start.add(dir.scale(length*.43)).add(out.scale(length));
    Vec3 p1=start.lerp(end,.35).add(m.scale(animated(seed,j,6,phase)*length*.13));
    Vec3 p2=start.lerp(end,.70).add(n.scale(animated(seed,j,7,phase)*length*.13));
    forks.add(path(new Vec3[]{start,p1,p2,end},new double[]{.52,.39,.23,.045}));
   }
  }
  double[] radii=new double[points.length];
  for(int i=0;i<radii.length;i++)radii[i]=.83+.17*Math.sin(Math.PI*i/segments);
  return new Geometry(path(points,radii),List.copyOf(forks));
 }
 static Path path(Vec3[] points,double[] scales){
  if(points.length<2||scales.length!=points.length)throw new IllegalArgumentException("path");
  Vec3[][] rings=new Vec3[points.length][SIDES];Vec3 n=null,prev=new Vec3(0,0,1);
  for(int i=0;i<points.length;i++){
   Vec3 d=i==0?points[1].subtract(points[0]):i==points.length-1?points[i].subtract(points[i-1]):points[i+1].subtract(points[i-1]);
   Vec3 t=unit(d,prev);prev=t;
   // Parallel transport by projecting previous radial direction into next plane.
   n=n==null?perpendicular(t):unit(n.subtract(t.scale(n.dot(t))),perpendicular(t));
   Vec3 m=t.cross(n).normalize();
   for(int j=0;j<SIDES;j++)rings[i][j]=n.scale(COS[j]).add(m.scale(SIN[j]));
  }
  return new Path(points,rings,scales);
 }
 static Vec3 vertex(Path p,int ring,int side,double radius){
  return p.centers()[ring].add(p.rings()[ring][side].scale(radius*p.radiusScale()[ring]));
 }
 static Vec3 relative(Vec3 world,Vec3 camera){return world.subtract(camera);}
}
