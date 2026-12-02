package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import net.minecraft.core.*;
import static org.junit.jupiter.api.Assertions.*;
class LargeEquipmentLayoutTest {
 @Test void boundsAndPortCells(){for(var k:LargeEquipmentLayout.values()){assertTrue(k.cells()<=112);for(int i=0;i<k.portCount();i++)assertTrue(k.portCell(i)>=0&&k.portCell(i)<k.cells(),k.id);}}
 @Test void rotationAndMasterRoundTrip(){var p=new BlockPos(100,70,-100);for(var k:LargeEquipmentLayout.values())for(Direction d:Direction.Plane.HORIZONTAL)for(int i=0;i<k.cells();i++)assertEquals(p,k.master(k.cell(p,d,i),d,i));}
 @Test void insulatorPortsStayOnConductorSide(){for(var k:new LargeEquipmentLayout[]{LargeEquipmentLayout.POST,LargeEquipmentLayout.POST_EHV,LargeEquipmentLayout.SUSPENSION,LargeEquipmentLayout.ANCHOR,LargeEquipmentLayout.ANCHOR_EHV}){assertTrue(k.portPoint(0).distanceTo(k.portPoint(1))<=8,k.id);assertEquals(k.portCell(0),k.portCell(1),k.id);}}
 @Test void bushingOppositeEnds(){for(var k:new LargeEquipmentLayout[]{LargeEquipmentLayout.BUSHING,LargeEquipmentLayout.BUSHING_EHV}){assertTrue(k.portPoint(0).y>k.height*16-6);assertTrue(k.portPoint(1).y<5);}}
 @Test void largestEquipment(){assertEquals(112,LargeEquipmentLayout.DISCONNECT_EHV.cells());assertEquals(80,LargeEquipmentLayout.BREAKER_EHV.cells());assertEquals(-2,LargeEquipmentLayout.GROUND.y(2));}
}
