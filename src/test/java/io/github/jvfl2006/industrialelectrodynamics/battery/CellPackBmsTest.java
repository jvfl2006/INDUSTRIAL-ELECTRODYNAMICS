package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CellPackBmsTest {
    @Test void passiveBalanceConsumesEnergy(){
        var d=CellPackDesign.auto(BatteryChemistry.LFP,LeadAcidDesign.Case.COMPACT,4,1,5,50,false);var p=d.compile();
        var s=CellPackPhysics.fresh(d,.4);var a=s.groups();a[0]=BatteryPhysics.fresh(.8);s=new CellPackPhysics.State(a,0,0);
        double start=CellPackPhysics.storedJ(p,s);var settings=new CellPackBms.Settings(true,true,.1);
        var shunts=CellPackBms.shunts(settings,false,s);assertTrue(shunts[0]>0);assertEquals(0,shunts[1]);
        var step=CellPackPhysics.prepare(p,s,.05,false,shunts);var next=CellPackPhysics.advance(p,step,step.terminalV(0),0,25);
        assertTrue(next.groups()[0].soc()<s.groups()[0].soc());assertTrue(next.balanceHeatJ()>0);
        assertEquals(start-CellPackPhysics.storedJ(p,next),CellPackPhysics.heatJ(next),.001);
    }
    @Test void optionalTripPolicyAllowsChargingEmptyPack(){
        var d=CellPackDesign.auto(BatteryChemistry.LTO,LeadAcidDesign.Case.COMPACT,4,1,5,50,false);var p=d.compile();
        var s=CellPackPhysics.fresh(d,0);assertEquals("",CellPackBms.trip(p,s,0));assertFalse(CellPackBms.trip(p,s,1).isEmpty());
        assertEquals("",CellPackBms.trip(p,s,-1));
    }
}
