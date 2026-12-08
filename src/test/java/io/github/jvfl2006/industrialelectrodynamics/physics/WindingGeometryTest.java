package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WindingGeometryTest{
 @Test void reinforcedSectionsIncreaseCopperLengthAccordingToInstalledTurns(){
  double ordinary=WindingGeometry.supervisorCopperLength(101,2,new int[0]);
  double firstReinforced=WindingGeometry.supervisorCopperLength(101,2,new int[]{4,1});
  double secondReinforced=WindingGeometry.supervisorCopperLength(101,2,new int[]{1,4});
  assertEquals(.4*101,ordinary,1e-12);
  assertEquals(.4*(2*51+50),firstReinforced,1e-12);
  assertEquals(.4*(51+2*50),secondReinforced,1e-12);
  assertTrue(WindingGeometry.supervisorResistance(firstReinforced)>WindingGeometry.supervisorResistance(ordinary));
  assertThrows(IllegalArgumentException.class,()->WindingGeometry.supervisorCopperLength(101,2,new int[]{1}));
 }
 @Test void sectionTurnsPreserveTotal(){int sum=0;for(int i=0;i<3;i++)sum+=WindingGeometry.sectionTurns(701,3,i);assertEquals(701,sum);}
 @Test void monumentalWindingsDistributeExactlyAcrossPhysicalSections(){
  assertEquals(40_000,WindingGeometry.capacity(100));
  int total=0;
  for(int i=0;i<100;i++)total+=WindingGeometry.sectionTurns(39_951,100,i);
  assertEquals(39_951,total);
  assertThrows(IllegalArgumentException.class,()->WindingGeometry.sectionTurns(40_001,100,0));
 }
 @Test void capacityAndVisualFill(){assertEquals(400,WindingGeometry.capacity(1));assertEquals(800,WindingGeometry.capacity(2));assertThrows(IllegalArgumentException.class,()->WindingGeometry.sectionTurns(401,1,0));assertTrue(WindingGeometry.bands(400)>WindingGeometry.bands(10));assertTrue(WindingGeometry.radius(400)>WindingGeometry.radius(10));}
}
