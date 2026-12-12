package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import net.minecraft.world.phys.Vec3;
import static org.junit.jupiter.api.Assertions.*;
class ArcSurfaceLightingTest{
 @Test void reflectionFallsWithDistanceAndBackfacesStayDark(){
  Vec3 a=new Vec3(0,1,0),b=new Vec3(2,1,0),p=new Vec3(1,0,0),up=new Vec3(0,1,0);
  assertEquals(new Vec3(1,1,0),ArcSurfaceLighting.closest(a,b,p));
  double near=ArcSurfaceLighting.weight(a,b,p,up,1000,true);
  assertTrue(near>0);assertEquals(0,ArcSurfaceLighting.weight(a,b,p,up.scale(-1),1000,true));
  assertTrue(ArcSurfaceLighting.weight(a,b,new Vec3(1,-2,0),up,1000,true)<near);
  assertEquals(0,ArcSurfaceLighting.weight(a,b,new Vec3(1,-100,0),up,1000,true));
  assertTrue(ArcSurfaceLighting.radius(1000,true)>ArcSurfaceLighting.radius(1000,false));
 }
}
