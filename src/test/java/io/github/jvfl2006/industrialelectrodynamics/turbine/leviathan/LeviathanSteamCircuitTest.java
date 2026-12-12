package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LeviathanSteamCircuitTest {
    private static final SteamExpansion.State IN=new SteamExpansion.State(1000000,600,3000000,6500);
    private static final SteamExpansion.State OUT=new SteamExpansion.State(100000,400,2600000,7000);
    private static LeviathanSteamCircuit.Plan prepare(LeviathanSteamCircuit c,int max){
        return c.prepare(max,.001,IN,OUT,2400000,.8,.9);
    }
    @Test void simulatedFillAndDrainDoNotChangeSnapshot(){
        var c=new LeviathanSteamCircuit(100,100);
        var before=c.snapshot();
        assertEquals(100,c.fill(SteamGrade.ULTRA,150,true));
        assertSame(before,c.snapshot());
        assertEquals(100,c.fill(SteamGrade.ULTRA,150,false));
        assertEquals(0,c.fill(SteamGrade.NORMAL,10,false));
        var plan=prepare(c,100);
        assertNotNull(plan);assertEquals(10,plan.transfer().consumedMb());assertTrue(c.commit(plan));
        var after=c.snapshot();
        assertEquals(100,c.drain(SteamGrade.SUPER,100,true));assertSame(after,c.snapshot());
        assertFalse(c.commit(plan));assertNull(prepare(c,100));
    }
    @Test void stalePlanCannotDuplicateSteam(){
        var c=new LeviathanSteamCircuit(100,100);
        c.fill(SteamGrade.ULTRA,10,false);
        var plan=prepare(c,10);
        c.fill(SteamGrade.ULTRA,1,false);
        assertFalse(c.commit(plan));
        assertEquals(11,c.snapshot().inletMb());assertEquals(0,c.snapshot().exhaustMb());
        assertTrue(c.commit(prepare(c,10)));
        assertEquals(1,c.snapshot().inletMb());assertEquals(100,c.snapshot().exhaustMb());
    }
    @Test void snapshotRoundTripAndIncompatibleExhaust(){
        var c=new LeviathanSteamCircuit(1000,100);
        c.fill(SteamGrade.NORMAL,100,false);
        assertTrue(c.commit(prepare(c,100)));
        var saved=c.snapshot();
        var restored=new LeviathanSteamCircuit(1000,100);restored.restore(saved);
        assertEquals(saved,restored.snapshot());
        restored.fill(SteamGrade.ULTRA,1,false);
        assertNull(prepare(restored,1));
        assertEquals(1,restored.drain(SteamGrade.SPENT,1,false));
        assertTrue(restored.commit(prepare(restored,1)));
        assertThrows(IllegalArgumentException.class,()->restored.restore(new LeviathanSteamCircuit.Snapshot(null,1,null,0,0)));
    }
}
