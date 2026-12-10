package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SupervisorAssemblyClassTest {
    @Test void allLegacySupervisorsAcceptTheSameValidMagneticLoop(){
        for(var family:SupervisorAssemblyClass.values()){
            assertTrue(family.accepts(8,1,1,0));
            assertFalse(family.accepts(7,1,1,100));
            assertFalse(family.accepts(32,0,2,100));
        }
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
