package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CellPackDesignTest {
    @Test void allCellChemistriesFitAllEnclosures(){
        for(var c:BatteryChemistry.values())if(c!=BatteryChemistry.LEAD_AGM)
            for(var box:LeadAcidDesign.Case.values()){
                var d=CellPackDesign.auto(c,box,4,2,5,50,false);
                var p=d.compile();assertEquals(8,p.cells());assertEquals(c.nominalV/c.series*4,p.nominalV(),1e-9);
                assertEquals(c.ah/c.parallel*2,p.ah(),1e-9);assertTrue(p.occupiedFraction()<1);
            }
    }
    @Test void geometryAndCopperAreNotCosmetic(){
        var a=CellPackDesign.auto(BatteryChemistry.LFP,LeadAcidDesign.Case.COMPACT,4,1,5,10,false);
        var b=CellPackDesign.auto(BatteryChemistry.LFP,LeadAcidDesign.Case.COMPACT,4,1,5,100,false);
        assertTrue(a.compile().busbarR()>b.compile().busbarR());assertTrue(b.compile().copperKg()>a.compile().copperKg());
        int[] bad=a.slots();bad[1]=bad[0];assertThrows(IllegalArgumentException.class,()->new CellPackDesign(a.chemistry(),a.enclosure(),4,1,5,10,false,bad).compile());
        assertNotEquals(a.slots()[0],a.move(0,a.slots()[1]).slots()[0]);
    }
    @Test void seriesGroupsConserveEnergyAndCanDiffer(){
        var d=CellPackDesign.auto(BatteryChemistry.LFP,LeadAcidDesign.Case.COMPACT,4,2,5,50,false);
        var p=d.compile();var init=CellPackPhysics.fresh(d,.5);var g=init.groups();g[0]=BatteryPhysics.fresh(.3);
        var s=new CellPackPhysics.State(g,0,0);double start=CellPackPhysics.storedJ(p,s);
        for(int k=0;k<200;k++){var step=CellPackPhysics.prepare(p,s,.05,false);double i=k%2==0?10:-7;s=CellPackPhysics.advance(p,step,step.terminalV(i),i,25);}
        assertEquals(start-CellPackPhysics.storedJ(p,s),s.terminalJ()+CellPackPhysics.heatJ(s),.01);
        assertTrue(CellPackPhysics.maxSOC(s)>CellPackPhysics.minSOC(s));assertTrue(s.busbarHeatJ()>0);
    }
    @Test void emptyGroupAndExternalProtection(){
        var d=CellPackDesign.auto(BatteryChemistry.LTO,LeadAcidDesign.Case.COMPACT,4,1,5,50,false);
        var p=d.compile();var s=CellPackPhysics.fresh(d,.5);var g=s.groups();g[0]=BatteryPhysics.fresh(0);
        s=new CellPackPhysics.State(g,0,0);assertTrue(CellPackPhysics.protection(p,s,0).dischargeBlocked());
        var step=CellPackPhysics.prepare(p,s,.05,true);assertEquals(0,step.emf());assertEquals(BatteryPhysics.OPEN_R,step.resistance());
        var n=CellPackPhysics.advance(p,step,0,0,25);assertFalse(n.groups()[1].failed());
    }
}
