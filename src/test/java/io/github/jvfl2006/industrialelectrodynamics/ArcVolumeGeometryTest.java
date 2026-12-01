package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ArcVolumeGeometryTest {
 private static void near(Vec3 a,Vec3 b,double tol){assertTrue(a.distanceTo(b)<tol,a+" != "+b);}
 @Test void fixedEndsAndRingCentersAcrossFrames(){
  Vec3 a=new Vec3(100,68,2),b=new Vec3(103,69,1);
  for(int frame=0;frame<60;frame++){
   var g=ArcVolumeGeometry.build(a,b,124,frame/7d,.8,true);
   var p=g.main();assertEquals(a,p.centers()[0]);assertEquals(b,p.centers()[p.centers().length-1]);
   for(int i=0;i<p.centers().length;i++){
    Vec3 sum=Vec3.ZERO;for(int j=0;j<6;j++)sum=sum.add(ArcVolumeGeometry.vertex(p,i,j,.04));
    near(sum.scale(1./6),p.centers()[i],1e-10);
   }
   for(var branch:g.branches()){boolean found=false;for(Vec3 center:p.centers())if(center.equals(branch.centers()[0]))found=true;assertTrue(found);}
  }
 }
 @Test void cameraTranslationOnlyAtProjection(){
  Vec3 a=new Vec3(30000000,60,-30000000),b=a.add(3,1,1),c1=a.add(0,2,-5),c2=a.add(-2,3,5);
  var g=ArcVolumeGeometry.build(a,b,12,3,.7,true);
  for(int i=0;i<g.main().centers().length;i++)for(int j=0;j<6;j++){
   Vec3 w=ArcVolumeGeometry.vertex(g.main(),i,j,.03);
   near(ArcVolumeGeometry.relative(w,c1).add(c1),w,1e-8);
   near(ArcVolumeGeometry.relative(w,c2).add(c2),w,1e-8);
   near(ArcVolumeGeometry.relative(w,c1).subtract(ArcVolumeGeometry.relative(w,c2)),c2.subtract(c1),1e-8);
  }
 }
 @Test void verticalAndShortArcsAreFinite(){
  for(Vec3 b:new Vec3[]{new Vec3(0,6,0),new Vec3(0,-6,0),new Vec3(.02,0,0),new Vec3(0,0,2)}){
   var p=ArcVolumeGeometry.build(Vec3.ZERO,b,1,2,.5,true).main();
   for(var ring:p.rings())for(var v:ring){assertTrue(Double.isFinite(v.lengthSqr()));assertEquals(1,v.length(),1e-8);}
   assertEquals(b,p.centers()[p.centers().length-1]);
  }
 }
 @Test void deterministicIndependentOfRenderCalls(){
  Vec3 a=new Vec3(1,2,3),b=new Vec3(3,4,5);
  var g=ArcVolumeGeometry.build(a,b,5,1.5,.9,true);var h=ArcVolumeGeometry.build(a,b,5,1.5,.9,true);
  assertArrayEquals(g.main().centers(),h.main().centers());assertEquals(g.branches().size(),h.branches().size());
  for(int i=0;i<g.branches().size();i++)assertArrayEquals(g.branches().get(i).centers(),h.branches().get(i).centers());
 }
}
