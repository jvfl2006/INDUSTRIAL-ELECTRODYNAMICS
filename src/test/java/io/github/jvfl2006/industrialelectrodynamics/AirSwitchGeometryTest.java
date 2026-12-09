package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AirSwitchGeometryTest {
    @Test void uhvGapComesFromTheWiderPhysicalAssembly(){
        var layout=LargeEquipmentLayout.of(GridKind.DISCONNECT_UHV);
        var geometry=AirSwitchGeometry.of(layout);
        assertEquals(14,geometry.hingeMetres());
        assertEquals(300,layout.cells());
        assertTrue(layout.bladeTip(0,0).y<layout.height*16);
        assertTrue(geometry.gap(0)>AirSwitchGeometry.of(LargeEquipmentLayout.of(GridKind.DISCONNECT_EHV)).gap(0));
        var open=GridBranchDynamics.gap(GridKind.DISCONNECT_UHV,geometry.gap(0),0,false,0);
        assertFalse(ArcPhysics.canStrike(GridKind.DISCONNECT_UHV.voltage*Math.sqrt(2),open));
        assertEquals(0,layout.bladeTip(0,1).distanceTo(layout.bladeTip(1,1)),1e-9);
    }

    @Test void gapMatchesExistingVisualDimensionsForEveryVariant(){
        for(var kind:GridKind.values())if(kind.airSwitch)for(boolean large:new boolean[]{false,true}){
            var layout=large?LargeEquipmentLayout.of(kind):null;
            var g=AirSwitchGeometry.of(layout);
            double previous=Double.POSITIVE_INFINITY;
            for(int frame=0;frame<=MotionProfile.STEPS;frame++){
                double expected=SwitchArcGeometry.gap(layout==null?MotionProfile.BLADE_LENGTH/16:layout.portPoint(0).distanceTo(layout.portPoint(1))/16,frame/(double)MotionProfile.STEPS,large);
                assertEquals(expected,g.gap(frame),0);
                assertTrue(g.gap(frame)<=previous);previous=g.gap(frame);
            }
            var root=new CompoundTag();var n=new CompoundTag();g.write(n);root.put("IEDGrid",n);
            assertEquals(g,AirSwitchGeometry.read(kind,root));
            n.putDouble("hingeMetres",Double.NaN);
            assertThrows(IllegalArgumentException.class,()->AirSwitchGeometry.read(kind,root));
        }
    }
}
