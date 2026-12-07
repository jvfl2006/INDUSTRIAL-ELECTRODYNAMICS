package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CellPackThermalTest {
    @Test void adjacentGroupsExchangeHeatWithoutGeneratingEnergy(){
        var d=CellPackDesign.auto(BatteryChemistry.LFP,LeadAcidDesign.Case.COMPACT,4,1,5,50,false);
        var p=d.compile();var thermal=new CellPackThermal(d,p);assertTrue(thermal.connections()>0);
        var s=CellPackPhysics.fresh(d,.5);var g=s.groups();
        g[0]=BatteryPhysics.restore(.5,1,0,90,0,0,0,0,false);
        s=new CellPackPhysics.State(g,0,0);
        var next=thermal.exchange(s,100,0,p.group().failureC);
        assertTrue(next.groups()[0].celsius()<90);
        assertTrue(next.groups()[1].celsius()>25);
        assertEquals(165,java.util.Arrays.stream(next.groups()).mapToDouble(BatteryPhysics.State::celsius).sum(),1e-9);
        assertEquals(CellPackPhysics.storedJ(p,s),CellPackPhysics.storedJ(p,next),1e-9);
        assertEquals(0,CellPackPhysics.heatJ(next),0);
    }
    @Test void supplementalHeatDoesNotDoubleCountLoss(){
        var d=CellPackDesign.auto(BatteryChemistry.LTO,LeadAcidDesign.Case.COMPACT,4,1,5,50,false);
        var p=d.compile();var thermal=new CellPackThermal(d,p);
        var s=CellPackPhysics.fresh(d,.5);s=new CellPackPhysics.State(s.groups(),100,0,20);
        var next=thermal.exchange(s,1,120,p.group().failureC);
        assertEquals(120,CellPackPhysics.heatJ(next),0);
        assertEquals(120,java.util.Arrays.stream(next.groups()).mapToDouble(g->g.celsius()-25).sum()*p.group().heatCapacity,1e-7);
    }
}
