package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import net.minecraft.world.phys.Vec3;
import static org.junit.jupiter.api.Assertions.*;
class CinematicArcGeometryTest {
 @Test void fixedEndpointsAndDeterministicWorldSpace(){
  Vec3 a=new Vec3(1000000,64,1000000),b=a.add(6,1,0);
  var s=CinematicArcGeometry.build(a,b,42,100.25,100000,3);
  var t=CinematicArcGeometry.build(a,b,42,100.25,100000,3);
  assertArrayEquals(s.main().centers(),t.main().centers());
  assertEquals(a,s.main().centers()[0]);assertEquals(b,s.main().centers()[s.segments()]);
  assertTrue(s.segments()<=72);assertTrue(s.filaments().size()<=20);
  for(var f:s.filaments())for(var p:f.path().centers())assertTrue(Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z));
 }
 @Test void energyAndDistanceAffectDetailWithoutMutatingEndpoints(){
  var a=Vec3.ZERO;var b=new Vec3(6,0,0);
  var low=CinematicArcGeometry.build(a,b,5,10,1,3);
  var high=CinematicArcGeometry.build(a,b,5,10,1000000,3);
  var distant=CinematicArcGeometry.build(a,b,5,10,1000000,1);
  assertTrue(high.filaments().size()>low.filaments().size());
  assertTrue(high.segments()>distant.segments());assertTrue(high.filaments().size()>distant.filaments().size());
  assertEquals(0,CinematicArcGeometry.energy(Double.NaN));
  assertEquals(3,CinematicArcGeometry.tier(5));assertEquals(1,CinematicArcGeometry.tier(50));
 }
 @Test void shortAndVerticalChannelsStayFinite(){
  for(Vec3 b:new Vec3[]{new Vec3(0,.02,0),new Vec3(0,7,0),new Vec3(7,0,0)}){
   var s=CinematicArcGeometry.build(Vec3.ZERO,b,1,1.2,10000,3);
   for(int i=0;i<s.main().centers().length;i++)for(int j=0;j<ArcVolumeGeometry.SIDES;j++){
    Vec3 p=ArcVolumeGeometry.vertex(s.main(),i,j,.03);assertTrue(Double.isFinite(p.lengthSqr()));
   }
  }
 }
}
