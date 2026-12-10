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
    @Test void industrialProgressionRequiresDifferentGameModules(){
        var hv=SupervisorAssemblyClass.INDUSTRIAL;var ehv=SupervisorAssemblyClass.HEAVY_INDUSTRIAL;
        assertFalse(hv.accepts(11,1,1,1));assertFalse(hv.accepts(12,1,1,0));assertTrue(hv.accepts(12,1,1,1));
        assertFalse(ehv.accepts(19,2,1,2));assertFalse(ehv.accepts(20,1,1,2));assertFalse(ehv.accepts(20,2,1,1));
        assertTrue(ehv.accepts(20,2,1,2));assertTrue(ehv.accepts(20,1,2,2));
    }
    @Test void virtualWindingPeakLimitsAreExplicitAndIndependentOfConnectorRatings(){
        assertEquals(150_000d,SupervisorAssemblyClass.STANDARD.gameInsulationPeak());
        assertEquals(1_500_000d,SupervisorAssemblyClass.INDUSTRIAL.gameInsulationPeak());
        assertEquals(5_000_000d,SupervisorAssemblyClass.HEAVY_INDUSTRIAL.gameInsulationPeak());
        assertEquals(15_000_000d,SupervisorAssemblyClass.MONUMENTAL.gameInsulationPeak());
        assertEquals(30_000_000d,SupervisorAssemblyClass.EXPERIMENTAL.gameInsulationPeak());
        assertEquals(36_000d,GridKind.IED_TERMINAL.voltage);
        assertEquals(145_000d,GridKind.BUSHING_145.voltage);
        assertEquals(550_000d,GridKind.BUSHING_EHV.voltage);
        assertEquals(1_200_000d,GridKind.DISCONNECT_UHV.voltage);
    }
    @Test void priorFamiliesKeepExistingAdmission(){
        for(var family:new SupervisorAssemblyClass[]{SupervisorAssemblyClass.STANDARD,SupervisorAssemblyClass.MONUMENTAL}){
            assertTrue(family.accepts(8,1,1));
            assertFalse(family.accepts(7,1,1));
            assertFalse(family.accepts(300,0,2));
        }
    }
}
