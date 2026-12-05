package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CableCutTest {
    @Test void materialAndCurrentRules(){
        assertEquals(new CableCut(10,0),CableCut.calculate(10,0,10,true));
        assertEquals(new CableCut(7,0),CableCut.calculate(10,0,10,false));
        assertEquals(new CableCut(10,2),CableCut.calculate(10,-20,10,true));
        assertEquals(new CableCut(7,4),CableCut.calculate(10,-20,10,false));
        assertEquals(new CableCut(1,1),CableCut.calculate(2,5,10,false));
        assertThrows(IllegalArgumentException.class,()->CableCut.calculate(2,5,0,true));
    }
}
