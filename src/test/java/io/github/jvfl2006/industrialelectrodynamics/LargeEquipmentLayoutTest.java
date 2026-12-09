package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import net.minecraft.core.*;
import static org.junit.jupiter.api.Assertions.*;
class LargeEquipmentLayoutTest {
 @Test void boundsAndPortCells(){for(var k:LargeEquipmentLayout.values()){assertTrue(k.cells()<=LargeEquipmentLayout.MAX_CELLS);for(int i=0;i<k.portCount();i++)assertTrue(k.portCell(i)>=0&&k.portCell(i)<k.cells(),k.id);}}
 @Test void rotationAndMasterRoundTrip(){var p=new BlockPos(100,70,-100);for(var k:LargeEquipmentLayout.values())for(Direction d:Direction.Plane.HORIZONTAL)for(int i=0;i<k.cells();i++)assertEquals(p,k.master(k.cell(p,d,i),d,i));}
 @Test void insulatorPortsStayOnConductorSide(){for(var k:new LargeEquipmentLayout[]{LargeEquipmentLayout.POST,LargeEquipmentLayout.POST_EHV,LargeEquipmentLayout.SUSPENSION,LargeEquipmentLayout.ANCHOR,LargeEquipmentLayout.ANCHOR_EHV}){assertTrue(k.portPoint(0).distanceTo(k.portPoint(1))<=8,k.id);assertEquals(k.portCell(0),k.portCell(1),k.id);}}
 @Test void bushingOppositeEnds(){for(var k:new LargeEquipmentLayout[]{LargeEquipmentLayout.BUSHING,LargeEquipmentLayout.BUSHING_EHV,LargeEquipmentLayout.BUSHING_MV,LargeEquipmentLayout.BUSHING_145}){assertTrue(k.portPoint(0).y>k.height*16-6);assertTrue(k.portPoint(1).y<5);}}
 @Test void largestEquipment(){assertEquals(324,LargeEquipmentLayout.DISCONNECT_EHV.cells());assertEquals(240,LargeEquipmentLayout.BREAKER_EHV.cells());assertEquals(-2,LargeEquipmentLayout.GROUND.y(2));}
 @Test void allVoltageClassesAndBladeSweep(){
  var standard=java.util.Set.of(36_000d,145_000d,245_000d,550_000d);
  var disconnector=java.util.Set.of(36_000d,145_000d,245_000d,550_000d,1_200_000d);
  for(var base:new GridKind[]{GridKind.BREAKER,GridKind.DISCONNECT,GridKind.EARTH_SWITCH,GridKind.CT,
      GridKind.PT,GridKind.ARRESTER,GridKind.BUSHING,GridKind.POST,GridKind.SUSPENSION,GridKind.ANCHOR}){
   var variants=java.util.Arrays.stream(GridKind.values()).filter(k->k.family==base).toList();
   var expected=base==GridKind.DISCONNECT?disconnector:standard;
   assertEquals(expected.size(),variants.size(),base.id);
   assertEquals(expected,variants.stream().map(k->k.voltage).collect(java.util.stream.Collectors.toSet()),base.id);
   for(var kind:variants){
    var layout=LargeEquipmentLayout.of(kind);
    assertNotNull(layout,kind.id);
    assertEquals(kind.terminals,layout.portCount(),kind.id);
    if(kind.airSwitch)for(int step=0;step<=4;step++)for(int i=0;i<2;i++){
     var tip=layout.bladeTip(i,step/4d);
     assertTrue(tip.y>=0&&tip.y<layout.height*16,kind.id);
    }
   }
  }
 }
 @Test void oldElectricalRatingsUnchanged(){assertEquals(0.0002,GridKind.DISCONNECT_EHV.resistance);assertEquals(2400,GridKind.DISCONNECT_EHV.rating);assertEquals(36000,GridKind.DISCONNECT_EHV.thermalCapacity());assertEquals(800,GridKind.BREAKER_EHV.thermalCapacity());assertEquals(12000,GridKind.DISCONNECT.thermalCapacity());assertEquals(8000,GridKind.EARTH_SWITCH.thermalCapacity());assertTrue(GridKind.BREAKER_EHV.breaker());}
}
