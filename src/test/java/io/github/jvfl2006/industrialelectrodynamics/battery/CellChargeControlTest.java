package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CellChargeControlTest {
    @Test void lithiumTaperRequiresActualLoadAndDoesNotFloat(){
        var s=new CellChargeControl.Settings(BatteryChemistry.LFP,4,1,20,true);
        var h=CellChargeControl.State.fresh();for(int i=0;i<100;i++)h=CellChargeControl.sample(s,h,s.targetV(),0,1);assertFalse(h.complete());
        h=CellChargeControl.sample(s,h,12,20,1);for(int i=0;i<31;i++)h=CellChargeControl.sample(s,h,s.targetV()-.01,1,1);assertTrue(h.complete());
    }
    @Test void nickelUsesDistinctTermination(){
        var s=new CellChargeControl.Settings(BatteryChemistry.NIMH,10,1,.5,true);
        assertEquals(CellChargeControl.Mode.NICKEL_CC,s.mode());var h=CellChargeControl.State.fresh();
        h=CellChargeControl.sample(s,h,14,.5,3600);h=CellChargeControl.sample(s,h,13.9,.5,31);assertTrue(h.complete());
    }
}
