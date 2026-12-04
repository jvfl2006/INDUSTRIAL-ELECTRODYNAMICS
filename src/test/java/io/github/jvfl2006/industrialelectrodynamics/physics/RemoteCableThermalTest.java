package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RemoteCableThermalTest {
    private RemoteCableThermal.State start(){
        return new RemoteCableThermal.State(CableProfile.IED_COPPER_16_INSULATED,20,22,200,2,22,175,0,2,false,false);
    }
    @Test void heatingCoolingAndFailureAreMonotonicWhereExpected(){
        var s=start();var heated=RemoteCableThermal.advance(s,500,.05,true);
        assertTrue(heated.temperature()>s.temperature());assertTrue(heated.resistance()>s.resistance());
        var cool=RemoteCableThermal.advance(heated,0,.05,true);assertTrue(cool.temperature()<heated.temperature());
        assertEquals(heated,RemoteCableThermal.advance(heated,500,.05,false));
        s=start();
        for(int i=0;i<100&&!s.conductorFailed();i++)s=RemoteCableThermal.advance(s,4000,.05,true);
        assertTrue(s.insulationFailed());assertTrue(s.conductorFailed());assertEquals(RemoteCableThermal.OPEN_R,s.resistance());
        assertEquals(s,RemoteCableThermal.advance(s,0,.05,true));
    }
}
