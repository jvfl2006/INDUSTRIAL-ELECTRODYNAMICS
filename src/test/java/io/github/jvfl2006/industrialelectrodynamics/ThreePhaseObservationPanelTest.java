package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ThreePhaseObservationPanelTest {
    private static CompoundTag sample(){
        var t=new CompoundTag();t.putString("kind","phase");var rows=new ListTag();
        for(int i=0;i<3;i++){var row=new CompoundTag();row.putBoolean("measured",true);row.putDouble("vrms",24+i);row.putDouble("irms",i);rows.add(row);}
        t.put("phases",rows);return t;
    }
    @Test void preservesOnlyCurrentFiniteMeasuredRows(){
        var t=sample();var before=t.copy();var p=ThreePhaseObservationPanel.project(t,false);
        assertEquals("measured",p.getString("status"));assertEquals(26.0,p.getList("phases",10).getCompound(2).getDouble("vrms"));assertEquals(before,t);
        t.getList("phases",10).getCompound(1).putDouble("vrms",Double.NaN);
        var incomplete=ThreePhaseObservationPanel.project(t,false);
        assertEquals("pending",incomplete.getString("status"));assertFalse(incomplete.getList("phases",10).getCompound(1).getBoolean("measured"));
    }
    @Test void noReadingsFromSuspendedOrUnsupportedDevice(){
        assertTrue(ThreePhaseObservationPanel.project(sample(),true).getList("phases",10).isEmpty());
        var t=sample();t.putBoolean("board",true);
        assertEquals("unsupported",ThreePhaseObservationPanel.project(t,false).getString("status"));
        var empty=new CompoundTag();empty.putString("kind","phase");
        assertEquals("pending",ThreePhaseObservationPanel.project(empty,false).getString("status"));
    }
}
