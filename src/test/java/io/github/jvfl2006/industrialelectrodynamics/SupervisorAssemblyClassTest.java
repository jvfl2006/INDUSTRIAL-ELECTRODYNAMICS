package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SupervisorAssemblyClassTest {
    @Test void experimentalRequiresDistinctGameAssembly(){
        var e=SupervisorAssemblyClass.EXPERIMENTAL;
        assertFalse(e.accepts(31,2,2));
        assertFalse(e.accepts(32,1,3));
        assertFalse(e.accepts(32,3,1));
        assertTrue(e.accepts(32,2,2));
        assertTrue(e.accepts(300,2,2));
    }
    @Test void priorFamiliesKeepExistingAdmission(){
        for(var family:new SupervisorAssemblyClass[]{SupervisorAssemblyClass.STANDARD,SupervisorAssemblyClass.MONUMENTAL}){
            assertTrue(family.accepts(8,1,1));
            assertFalse(family.accepts(7,1,1));
            assertFalse(family.accepts(300,0,2));
        }
    }
}
