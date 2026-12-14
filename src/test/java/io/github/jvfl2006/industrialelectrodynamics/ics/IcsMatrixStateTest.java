package io.github.jvfl2006.industrialelectrodynamics.ics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IcsMatrixStateTest {
    @Test void slotsHaveIndependentTargetsAndDoNotShiftWhenCleared(){
        var state=new IcsMatrixState();
        state.set(0,101,"rpm");state.set(5,515,"hbm_flux");
        assertEquals(2,state.size());
        state.clear(0);
        assertNull(state.get(0));
        assertEquals("hbm_flux",state.get(5).metric());
        assertEquals(1,state.size());
    }
    @Test void refusesInvalidMetricsAndOutOfRangeSlots(){
        var state=new IcsMatrixState();
        assertThrows(IllegalArgumentException.class,()->state.set(1,0,""));
        assertThrows(IllegalArgumentException.class,()->state.set(1,0,"FUN:selfdestruct"));
        assertThrows(IndexOutOfBoundsException.class,()->state.set(6,0,"rpm"));
        assertThrows(IndexOutOfBoundsException.class,()->state.clear(-1));
        assertEquals(0,state.size());
    }
    @Test void fixedSlotSnapshotIsImmutable(){
        var state=new IcsMatrixState();
        state.set(1,100,"power_w");
        var copy=state.snapshot();
        state.clear(1);
        assertNotNull(copy.get(1));
        assertEquals(6,copy.size());
        assertThrows(UnsupportedOperationException.class,()->copy.set(1,null));
    }
}
