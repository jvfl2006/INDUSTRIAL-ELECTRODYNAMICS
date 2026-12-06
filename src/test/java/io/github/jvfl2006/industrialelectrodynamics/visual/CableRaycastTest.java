package io.github.jvfl2006.industrialelectrodynamics.visual;

import java.util.List;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CableRaycastTest {
    private static CableVisual routed(){
        var a=new Vec3(0,0,0);var b=new Vec3(4,0,0);
        return new CableVisual(UUID.randomUUID(),a,b,1,1,.08f,new ResourceLocation("industrialelectrodynamics","textures/special/copper_wire.png"),-1,List.of(a,b));
    }
    @Test void hitVisibleCableNotNearbyAir(){
        var v=routed();
        assertTrue(CableRaycast.pick(v,new Vec3(2,1,0),new Vec3(2,-1,0),false).isPresent());
        assertTrue(CableRaycast.pick(v,new Vec3(2,1,.2),new Vec3(2,-1,.2),false).isEmpty());
        assertTrue(CableRaycast.pick(v,new Vec3(2,1,0),new Vec3(2,.4,0),false).isEmpty());
    }
    @Test void catenaryDoesNotPickEmptyDiagonalBox(){
        var a=new Vec3(0,0,0);var b=new Vec3(4,0,4);
        var v=new CableVisual(UUID.randomUUID(),a,b,1.2,1.2,.06f,new ResourceLocation("industrialelectrodynamics","textures/special/copper_wire.png"),-1);
        var segment=v.mesh(.5).columns().values().iterator().next().get(0);var q=segment.a().lerp(segment.b(),.5);
        assertTrue(CableRaycast.pick(v,q.add(0,1,0),q.add(0,-1,0),false).isPresent());
        assertTrue(CableRaycast.pick(v,new Vec3(0,1,4),new Vec3(0,-3,4),false).isEmpty());
    }
}
