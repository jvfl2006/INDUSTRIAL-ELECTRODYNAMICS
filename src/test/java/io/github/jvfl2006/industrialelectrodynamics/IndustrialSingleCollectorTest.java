package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Geometry, orientation and phase identity for ONE registered pickup. */
class IndustrialSingleCollectorTest {
    @Test void collectorHasFourDistinctBuiltInTerminalsInEveryAxis() {
        assertEquals(4,EmbeddedGeneratorDevices.terminals(EmbeddedGeneratorDevices.AC_STAR));
        for(var axis:Direction.Axis.values()){
            var boxes=IndustrialCollectorGeometry.terminals(axis);
            assertEquals(4,boxes.length);
            for(int i=0;i<4;i++) {
                assertNotNull(boxes[i],"missing physical phase "+i+" for "+axis);
                assertTrue(boxes[i].getOrigin().y>3.4,"industrial lugs must be high");
                assertTrue(boxes[i].check(boxes[i].getOrigin()));
                for(int j=0;j<4;j++)if(i!=j) {
                    assertFalse(boxes[j].check(boxes[i].getOrigin()),"phase terminals overlapped");
                    assertTrue(boxes[i].getOrigin().distanceTo(boxes[j].getOrigin())>=1.2,
                        "each neighbouring phase needs at least 1.2m centre separation");
                }
            }
            assertEquals(5.0,axis==Direction.Axis.X
                ?IndustrialCollectorGeometry.bounds(axis).getZsize()
                :IndustrialCollectorGeometry.bounds(axis).getXsize(),1e-8);
            assertEquals(4.0,IndustrialCollectorGeometry.bounds(axis).getYsize(),1e-8);
            assertEquals(3.0,axis==Direction.Axis.X
                ?IndustrialCollectorGeometry.bounds(axis).getXsize()
                :IndustrialCollectorGeometry.bounds(axis).getZsize(),1e-8);
        }
    }
    @Test void modelBusbarOriginsPreserveNativeABCNeutralOrder() {
        assertEquals(-1.375,IndustrialCollectorGeometry.lateral(0),1e-10);
        assertEquals(-.125,IndustrialCollectorGeometry.lateral(1),1e-10);
        assertEquals(1.125,IndustrialCollectorGeometry.lateral(2),1e-10);
        assertEquals(2.375,IndustrialCollectorGeometry.lateral(3),1e-10);
        var x=IndustrialCollectorGeometry.terminals(Direction.Axis.X);
        var z=IndustrialCollectorGeometry.terminals(Direction.Axis.Z);
        for(int i=0;i<4;i++) {
            assertEquals(1.0-z[i].getOrigin().x,x[i].getOrigin().z,1e-10);
            assertEquals(.5,x[i].getOrigin().x,1e-10);
            assertEquals(.5,z[i].getOrigin().z,1e-10);
        }
    }
    @Test void oldRemoteConnectorTopologyIsNotNeeded() {
        var state=new net.minecraft.nbt.CompoundTag();
        var master=new EmbeddedPermanentGrid.Device(new java.util.UUID(0,5),
            new net.minecraft.core.BlockPos(20,70,20).asLong(),
            EmbeddedGeneratorDevices.AC_STAR,state);
        assertTrue(NativeGeneratorTopology.contacts(java.util.List.of(master)).isEmpty());
        assertEquals(4,EmbeddedPersistentGridDevice.terminals(master.type()));
    }
}
