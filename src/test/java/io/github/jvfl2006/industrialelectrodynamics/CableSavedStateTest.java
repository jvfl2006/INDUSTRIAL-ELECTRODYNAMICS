package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CableSavedStateTest {
    private static CableSavedState state(){
        return new CableSavedState(new CableSavedState.Endpoint(new BlockPos(0,64,0),0),
            new CableSavedState.Endpoint(new BlockPos(16,64,0),1),
            new ResourceLocation("industrialelectrodynamics","ied_copper_16_bare"),8,-1,
            115,1,true,false,new BlockPos(8,64,0),new Vec3(.5,64,0),new Vec3(16.5,64,0));
    }
    @Test void roundTripKeepsBurnedMaterialAndThermalState(){
        var s=state();assertEquals(s,CableSavedState.read(s.write()));
        assertTrue(s.insulationFailed());assertFalse(s.conductorFailed());
    }
    @Test void relocationMovesEndpointsAndGeometryTogether(){
        var s=state();var moved=s.relocate(new BlockPos(8,64,32));
        assertEquals(new BlockPos(0,64,32),moved.a().pos());
        assertEquals(new BlockPos(16,64,32),moved.b().pos());
        assertEquals(s.pointA().add(0,0,32),moved.pointA());
        assertEquals(s.item(),moved.item());
    }
    @Test void malformedDataRejected(){
        var tag=state().write();tag.putInt("Count",0);
        assertThrows(IllegalArgumentException.class,()->CableSavedState.read(tag));
        var invalid=state().write();invalid.putFloat("Temperature",Float.NaN);assertThrows(IllegalArgumentException.class,()->CableSavedState.read(invalid));
    }
}
