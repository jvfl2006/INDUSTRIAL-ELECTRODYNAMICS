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
    @Test void airSwitchFailureAndExtinctionSurviveSavedArcChannel(){
        var kind=GridKind.DISCONNECT;
        var geometry=AirSwitchGeometry.of(LargeEquipmentLayout.DISCONNECT);
        var d=new GridBranchDynamics();var s=fresh(true);
        var closed=GridBranchDynamics.gap(kind,geometry.gap(20),20,false,0);
        assertEquals(kind.resistance,d.resistance(kind,s,0,false,20,closed));
        s=d.advance(kind,s,kind.rating,1,100,.001,closed).state();
        s=new GridBranchDynamics.State(false,false,false,false,349,0,0,0,0);
        var opening=GridBranchDynamics.gap(kind,geometry.gap(19),19,false,0);
        assertTrue(d.resistance(kind,s,0,false,19,opening)>kind.resistance);
        assertTrue(d.arcing());
        var saved=d.save();var restored=new GridBranchDynamics();restored.load(saved);
        assertEquals(saved,restored.save());
        var step=d.advance(kind,s,kind.rating,50000,100,.05,opening);
        var replay=restored.advance(kind,s,kind.rating,50000,100,.05,opening);
        assertEquals(step,replay);
        assertTrue(step.arcJ()>0);assertTrue(step.state().failed());assertTrue(step.state().tripped());
        var failed=step.state();
        for(int i=0;i<100;i++){
            var gap=GridBranchDynamics.gap(kind,geometry.gap(0),0,true,failed.wear());
            restored.resistance(kind,failed,0,false,0,gap);
            failed=restored.advance(kind,failed,kind.rating,0,0,.001,gap).state();
        }
        assertFalse(restored.arcing());assertTrue(failed.failed());
        assertEquals(GridProtection.OPEN_R,restored.resistance(kind,failed,0,false,0,opening));
    }
}
