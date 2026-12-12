package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import net.minecraft.core.Direction;
import static org.junit.jupiter.api.Assertions.*;
class UrbanLightProjectionTest {
 @Test void distinctReachAndFalloff(){
  assertEquals(56,UrbanLightProjection.range(LabKind.URBAN_FLOODLIGHT));
  assertEquals(40,UrbanLightProjection.range(LabKind.URBAN_STREET_LED));
  assertTrue(UrbanLightProjection.range(LabKind.URBAN_HIGH_BAY)>UrbanLightProjection.range(LabKind.URBAN_CEILING_LED));
  assertTrue(UrbanLightProjection.levelAt(15,20,36)>0);
  assertEquals(0,UrbanLightProjection.levelAt(15,37,36));
  assertEquals(0,UrbanLightProjection.levelAt(0,8,36));
  assertTrue(UrbanLightProjection.levelAt(15,8,36)>UrbanLightProjection.levelAt(15,24,36));
 }
 @Test void beamsRotateAndPointDown(){
  var north=UrbanLightProjection.directions(LabKind.URBAN_FLOODLIGHT,Direction.NORTH).get(0);
  var east=UrbanLightProjection.directions(LabKind.URBAN_FLOODLIGHT,Direction.EAST).get(0);
  assertTrue(north.z<0&&north.y<0&&east.x>0&&east.y<0);
  assertTrue(UrbanLightProjection.directions(LabKind.URBAN_STREET_LED,Direction.NORTH).stream().allMatch(v->v.y<0));
 }
 @Test void tallStreetPoleIlluminatesRoadRatherThanAir(){
  var origin=new net.minecraft.core.BlockPos(0,16,0);
  var points=UrbanLightProjection.plan(origin,LabKind.URBAN_STREET_LED,Direction.NORTH,15,p->p.getY()<=0?UrbanLightProjection.Cell.OBSTACLE:UrbanLightProjection.Cell.OPEN);
  var ground=points.entrySet().stream().filter(e->e.getKey().getY()==3&&e.getValue()>=12).toList();
  assertTrue(ground.size()>=70,"raised road coverage: "+ground.size());
  assertTrue(points.keySet().stream().noneMatch(p->p.getY()==1),"no hotspots sitting on the road");
  int min=15,max=0;
  for(int x=-6;x<=6;x++)for(int z=-9;z<=3;z++){
   int brightest=0;for(var e:ground)brightest=Math.max(brightest,e.getValue()-Math.abs(x-e.getKey().getX())-Math.abs(z-e.getKey().getZ())-Math.abs(1-e.getKey().getY()));
   min=Math.min(min,brightest);max=Math.max(max,brightest);
  }
  assertTrue(min>=10,"dark central road: "+min);
  assertTrue(max-min<=3,"nonuniform central road: "+min+".."+max);
  assertTrue(points.size()<=UrbanLightProjection.MAX_POINTS);
  assertTrue(UrbanLightProjection.plan(origin,LabKind.URBAN_STREET_LED,Direction.NORTH,0,p->UrbanLightProjection.Cell.OPEN).isEmpty());
 }
 @Test void solidRoofStopsProjectedRays(){
  var origin=new net.minecraft.core.BlockPos(0,16,0);
  var points=UrbanLightProjection.plan(origin,LabKind.URBAN_STREET_LED,Direction.NORTH,15,p->p.getY()<=9?UrbanLightProjection.Cell.OBSTACLE:UrbanLightProjection.Cell.OPEN);
  assertTrue(points.keySet().stream().noneMatch(p->p.getY()<=9));
  assertTrue(points.keySet().stream().anyMatch(p->p.getY()==11||p.getY()==12));
 }
}
