package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class DM300SelectorTest {
    @Test void allModesAssignedExactlyOnce(){
        var set=EnumSet.noneOf(DM300Mode.class);
        for(var p:DM300Selector.POSITIONS)for(var m:p.modes){assertTrue(set.add(m));assertSame(p,DM300Selector.position(m));}
        assertEquals(EnumSet.allOf(DM300Mode.class),set);
    }
    @Test void eachDetentMapsToItsAngleAndWraps(){
        for(var p:DM300Selector.POSITIONS){
            double a=DM300Selector.angle(p);assertSame(p,DM300Selector.at(Math.sin(a),-Math.cos(a)));
            assertSame(p,DM300Selector.step(DM300Selector.step(p,1),-1));
            var m=p.modes[0];for(int i=0;i<p.modes.length;i++)m=p.next(m,1);assertSame(p.modes[0],m);
        }
    }
}
