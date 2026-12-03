package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DM300LeadGeometryTest {
    @Test void cableKeepsEndpointsAndSags(){
        var a=new Vec3(0,2,0);var b=new Vec3(4,2,0);var path=DM300LeadGeometry.cable(a,b);
        assertEquals(a,path.centers()[0]);assertEquals(b,path.centers()[path.centers().length-1]);
        assertTrue(path.centers()[path.centers().length/2].y<2);
        assertTrue(path.centers().length<=49);
        for(var row:path.rings())for(var p:row)assertEquals(1,p.length(),1e-8);
    }
    @Test void boundedReach(){assertTrue(DM300LeadGeometry.reachable(Vec3.ZERO,new Vec3(8,0,0)));assertFalse(DM300LeadGeometry.reachable(Vec3.ZERO,new Vec3(8.01,0,0)));}
}
