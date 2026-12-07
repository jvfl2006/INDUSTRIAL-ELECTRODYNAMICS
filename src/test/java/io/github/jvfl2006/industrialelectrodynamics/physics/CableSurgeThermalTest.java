package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CableSurgeThermalTest {
    private static RemoteCableThermal.State initial(){
        var p=CableProfile.IED_COPPER_16_INSULATED;return new RemoteCableThermal.State(p,1,25,p.thermalCapacity(1),0,25,175,0,20,false,false);
    }
    @Test void shortImpulseCanDamageInsulationWithoutMeltingCopper(){
        var s=initial();double i2t=100*s.capacity()/s.resistance();
        var next=RemoteCableThermal.advanceSurge(s,i2t,.05,true);
        assertEquals(125,next.temperature(),1e-8);assertTrue(next.insulationFailed());assertFalse(next.conductorFailed());
    }
    @Test void meltingDoesNotWaitForOrdinaryTimer(){
        var s=initial();double i2t=1200*s.capacity()/s.resistance();
        var next=RemoteCableThermal.advanceSurge(s,i2t,.05,true);
        assertTrue(next.conductorFailed());assertEquals(RemoteCableThermal.OPEN_R,next.resistance());assertTrue(next.insulationFailed());
        assertSame(s,RemoteCableThermal.advanceSurge(s,i2t,.05,false));
    }
}
