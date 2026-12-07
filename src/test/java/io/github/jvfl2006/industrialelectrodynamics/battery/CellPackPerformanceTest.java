package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CellPackPerformanceTest {
    @Test void temperatureAndLoadChangeAccessibilityNotChemicalInventory(){
        for(var c:BatteryChemistry.values())if(c!=BatteryChemistry.LEAD_AGM){
            var p=BatteryProfile.cellGroup(c,1,1);
            double i=p.ah*.2;
            assertTrue(p.resistance(.5,-10,1)>p.resistance(.5,25,1));
            assertTrue(CellPackPerformance.accessibleFraction(p,i,-10,1,0)<=CellPackPerformance.accessibleFraction(p,i,25,1,0));
            assertTrue(CellPackPerformance.accessibleFraction(p,i,25,1,0)>=CellPackPerformance.accessibleFraction(p,i*2,25,1,0));
            var s=BatteryPhysics.fresh(.5);assertEquals(BatteryPhysics.chemicalJ(p,s),BatteryPhysics.chemicalJ(p,BatteryPhysics.restore(.5,1,0,-10,0,0,0,0,false)),0);
        }
    }
    @Test void lfpPulseAndLegacyReferenceStaySeparate(){
        assertEquals(560,BatteryProfile.cellGroup(BatteryChemistry.LFP,1,1).pulse,0);
        assertEquals(280,BatteryProfile.reference(BatteryChemistry.LFP).pulse,0);
    }
    @Test void ltoHasSmallerColdResistanceMultiplierThanEnergyLithium(){
        var lto=BatteryProfile.cellGroup(BatteryChemistry.LTO,1,1);
        var li=BatteryProfile.cellGroup(BatteryChemistry.LI_ION,1,1);
        assertTrue(lto.resistance(.5,-10,1)/lto.resistance(.5,25,1)<li.resistance(.5,-10,1)/li.resistance(.5,25,1));
    }
}
