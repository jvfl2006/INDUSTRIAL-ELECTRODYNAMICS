package io.github.jvfl2006.industrialelectrodynamics.ics;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class RorMultiStateTest {
    @Test void independentSlotsAndRanges(){
        var state=new RorMultiState();var owner=UUID.randomUUID();
        state.bind(0,new RorMultiState.Binding(owner,"rpm"));
        state.bind(3,new RorMultiState.Binding(owner,"voltage"));
        state.range(3,new RorMultiState.Range(true,40,50));
        assertEquals("rpm",state.binding(0).channel());assertEquals("voltage",state.binding(3).channel());
        assertTrue(state.range(3).active(45));assertFalse(state.range(3).active(51));assertFalse(state.range(0).active(0));
        state.bind(0,null);assertTrue(state.any(4));assertFalse(state.any(3));
    }
    @Test void traceBoundedAndResetOnlyChangedSlot(){
        var state=new RorMultiState();var owner=UUID.randomUUID();
        state.bind(0,new RorMultiState.Binding(owner,"a"));state.bind(1,new RorMultiState.Binding(owner,"b"));
        for(int i=0;i<100;i++){state.record(0,new RorMultiState.Point(true,i));state.record(1,new RorMultiState.Point(false,0));}
        assertEquals(24,state.trace(0).size());assertEquals(76,state.trace(0).get(0).value());
        state.bind(0,new RorMultiState.Binding(owner,"a"));assertEquals(24,state.trace(0).size());
        state.bind(0,new RorMultiState.Binding(owner,"c"));assertTrue(state.trace(0).isEmpty());assertEquals(24,state.trace(1).size());
    }
    @Test void boundsAndInvalidInputRejected(){
        var state=new RorMultiState();assertThrows(IllegalArgumentException.class,()->state.bind(6,null));
        assertThrows(IllegalArgumentException.class,()->new RorMultiState.Range(true,3,2));
        assertThrows(IllegalArgumentException.class,()->new RorMultiState.Range(true,Double.NaN,2));
        assertThrows(IllegalArgumentException.class,()->new RorMultiState.Binding(UUID.randomUUID(),"invalid name"));
        assertThrows(IllegalArgumentException.class,()->new RorMultiState.Point(true,Double.POSITIVE_INFINITY));
    }
}
