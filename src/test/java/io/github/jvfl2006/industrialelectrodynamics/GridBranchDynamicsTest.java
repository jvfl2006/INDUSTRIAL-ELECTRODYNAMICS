package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class GridBranchDynamicsTest {
    private GridBranchDynamics.State fresh(boolean close){return new GridBranchDynamics.State(close,false,false,false,0,0,0,0,0);}
    @Test void fuseHandoffPreservesIrreversibleThermalTrip(){
        var a=new GridBranchDynamics();var b=new GridBranchDynamics();var x=fresh(true);var y=fresh(true);
        var k=GridKind.FUSE;var gap=GridBranchDynamics.gap(k,1,MotionProfile.STEPS,false,0);
        for(int i=0;i<100;i++){
            x=a.advance(k,x,100,1,150,.05,gap).state();y=b.advance(k,y,100,1,150,.05,gap).state();
            if(i%3==0){var t=b.save();b=new GridBranchDynamics();b.load(t);}
            assertEquals(x,y);
        }
        assertTrue(x.tripped());assertEquals(GridProtection.OPEN_R,b.resistance(k,y,0,false,MotionProfile.STEPS,gap));
    }
    @Test void remoteBreakerUsesSameOvercurrentThreshold(){
        var b=new GridBranchDynamics();var s=fresh(true);var k=GridKind.BREAKER;
        var gap=GridBranchDynamics.gap(k,1,MotionProfile.STEPS,false,0);
        assertEquals(k.resistance,b.resistance(k,s,0,false,MotionProfile.STEPS,gap));
        s=b.advance(k,s,k.rating,10,k.rating*9,.001,gap).state();
        assertTrue(s.tripped());assertFalse(s.requested());
        assertTrue(b.resistance(k,s,0,false,0,gap)>k.resistance);
    }
}
