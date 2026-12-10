package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RemoteCableThermalTest {
    private RemoteCableThermal.State start(){
        return new RemoteCableThermal.State(CableProfile.IED_COPPER_16_INSULATED,20,22,200,2,22,175,0,2,false,false);
    }
    @Test void coolingRemainsBoundedAndCannotEraseOverheatWhileStillHot(){
        var p=CableProfile.IED_COPPER_16_INSULATED;
        var s=new RemoteCableThermal.State(p,1,300,1,10000,25,175,0,20,true,false);
        var cooled=RemoteCableThermal.advance(s,0,.05,true);
        assertEquals(25,cooled.temperature(),1e-10);
        var hot=new RemoteCableThermal.State(p,1,300,10000,1,25,175,1,20,true,false);
        var next=RemoteCableThermal.advance(hot,0,.05,true);
        assertTrue(next.temperature()>175);assertEquals(2,next.overheatTicks());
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
