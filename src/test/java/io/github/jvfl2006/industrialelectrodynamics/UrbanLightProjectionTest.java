package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import net.minecraft.core.Direction;
import static org.junit.jupiter.api.Assertions.*;
class UrbanLightProjectionTest {
 @Test void distinctReachAndFalloff(){
  assertEquals(36,UrbanLightProjection.range(LabKind.URBAN_FLOODLIGHT));
  assertEquals(24,UrbanLightProjection.range(LabKind.URBAN_STREET_LED));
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
}
