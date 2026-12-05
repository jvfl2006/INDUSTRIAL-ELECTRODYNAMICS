package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CableEntityFrameTest {
    @Test void roundTripPreservesCoordinatesAndDefensiveState(){
        var state=new CompoundTag();state.putInt("Count",18);
        var frame=new CableEntityFrame(9,state,new Vec3(-32,64,0),new Vec3(32,80,0));
        state.putInt("Count",1);
        assertEquals(18,frame.state().getInt("Count"));
        var restored=CableEntityFrame.read(frame.write());
        assertEquals(frame,restored);
        restored.state().putInt("Count",2);
        assertEquals(18,restored.state().getInt("Count"));
        assertTrue(restored.newerThan(8));assertFalse(restored.newerThan(9));assertFalse(restored.newerThan(10));
    }
    @Test void malformedFramesAreRejected(){
        var state=new CompoundTag();var zero=Vec3.ZERO;
        assertThrows(IllegalArgumentException.class,()->new CableEntityFrame(-1,state,null,null));
        assertThrows(IllegalArgumentException.class,()->new CableEntityFrame(1,state,zero,null));
        assertThrows(IllegalArgumentException.class,()->new CableEntityFrame(1,state,zero,new Vec3(Double.NaN,0,0)));
        var tag=new CableEntityFrame(1,state,zero,new Vec3(1,0,0)).write();
        tag.remove("B");assertThrows(IllegalArgumentException.class,()->CableEntityFrame.read(tag));
        assertEquals(new CableEntityFrame(0,state,null,null),CableEntityFrame.read(new CableEntityFrame(0,state,null,null).write()));
    }
}
