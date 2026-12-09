package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GameOperationsPanelTest {
    @Test void alarmIndicatesMissingPartialWarningAndFaultSnapshots(){
        var panel=new CompoundTag();assertEquals(0,GameOperationsPanel.alarmMode(panel));
        panel.putBoolean("available",true);assertEquals(0,GameOperationsPanel.alarmMode(panel));
        panel.putInt("missingChunks",1);assertEquals(2,GameOperationsPanel.alarmMode(panel));panel.putInt("missingChunks",0);
        var rows=new net.minecraft.nbt.ListTag();var row=new CompoundTag();row.putString("status","registered");rows.add(row);
        panel.put("entries",rows);panel.putInt("count",1);assertEquals(1,GameOperationsPanel.alarmMode(panel));
        panel.putInt("missingChunks",1);assertEquals(2,GameOperationsPanel.alarmMode(panel));panel.putInt("missingChunks",0);
        panel.putInt("count",2);assertEquals(2,GameOperationsPanel.alarmMode(panel));
        panel.putInt("count",1);row.putString("status","incomplete");assertEquals(2,GameOperationsPanel.alarmMode(panel));
        row.putString("status","suspended");assertEquals(3,GameOperationsPanel.alarmMode(panel));
        panel.putBoolean("available",false);assertEquals(0,GameOperationsPanel.alarmMode(panel));
    }
    @Test void modeFiltersAndStatePrecedenceAreDeterministic(){
        assertFalse(GameOperationsPanel.accepts("conversion_operations_console",null));
        assertTrue(GameOperationsPanel.accepts("conversion_operations_console","converter:MV_RECTIFIER_3K3"));
        assertTrue(GameOperationsPanel.accepts("conversion_operations_console","generator:ac_single"));
        assertFalse(GameOperationsPanel.accepts("conversion_operations_console","grid:BREAKER"));
        assertTrue(GameOperationsPanel.accepts("substation_operations_console","supervisor"));
        assertTrue(GameOperationsPanel.accepts("substation_operations_console","grid:BREAKER"));
        assertFalse(GameOperationsPanel.accepts("substation_operations_console","converter:MV_RECTIFIER_3K3"));
        var n=new CompoundTag();n.putBoolean("enabled",true);
        assertEquals("pending",GameOperationsPanel.status(n,false));
        n.putBoolean("active",true);assertEquals("active",GameOperationsPanel.status(n,false));
        n.putString("fault","test");assertEquals("fault",GameOperationsPanel.status(n,false));
        n.putString("state","PENDING");assertEquals("fault",GameOperationsPanel.status(n,false));
        assertEquals("suspended",GameOperationsPanel.status(n,true));
        n=new CompoundTag();n.putBoolean("formed",false);assertEquals("incomplete",GameOperationsPanel.status(n,false));
        n=new CompoundTag();n.putBoolean("closed",false);assertEquals("open",GameOperationsPanel.status(n,false));
        n.putBoolean("closed",true);assertEquals("closed",GameOperationsPanel.status(n,false));
    }
}
