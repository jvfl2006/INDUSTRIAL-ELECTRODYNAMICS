package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CellPackNbtTest {
    @Test void roundTripAndMissingStateRejected(){
        var d=CellPackDesign.auto(BatteryChemistry.LFP,LeadAcidDesign.Case.COMPACT,4,2,5,75,true);
        var copy=CellPackNbt.design(CellPackNbt.design(d));assertArrayEquals(d.slots(),copy.slots());assertEquals(d.busbarMm2(),copy.busbarMm2());assertTrue(copy.reversed());
        var fresh=CellPackPhysics.fresh(d,.5);var g=fresh.groups();g[0]=BatteryPhysics.fresh(.2);
        var state=new CellPackPhysics.State(g,42,-18);
        var restored=CellPackNbt.state(CellPackNbt.state(state),d);
        assertEquals(.2,restored.groups()[0].soc());assertEquals(.5,restored.groups()[1].soc());assertEquals(42,restored.busbarHeatJ());
        assertThrows(IllegalArgumentException.class,()->CellPackNbt.state(new CompoundTag(),d));
    }
    @Test void assemblyStartsEmptyAndNeedsMaterialAuthorization(){
        var d=CellPackDesign.auto(BatteryChemistry.LTO,LeadAcidDesign.Case.COMPACT,4,1,5,50,false);
        var model=new EmbeddedCellPackDevice(d.chemistry(),d.enclosure(),new CompoundTag());
        model.setDesign(d,true,false);assertFalse(model.livePanel(false).getBoolean("configured"));
        assertThrows(IllegalArgumentException.class,()->model.setDesign(d,false,false));
        model.setDesign(d,false,true);assertEquals(0,model.livePanel(false).getDouble("chemicalJ"));
        assertThrows(IllegalArgumentException.class,()->model.setDesign(d,false,true));
        var restored=new EmbeddedCellPackDevice(d.chemistry(),d.enclosure(),model.snapshot());
        assertTrue(restored.livePanel(false).getBoolean("configured"));
        assertEquals(0,restored.livePanel(false).getDouble("soc"));
    }
}
