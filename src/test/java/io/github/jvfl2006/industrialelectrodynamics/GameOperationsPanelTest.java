package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GameOperationsPanelTest {
    @Test void modeFiltersAndStatePrecedenceAreDeterministic(){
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
        assertEquals("suspended",GameOperationsPanel.status(n,true));
        n=new CompoundTag();n.putBoolean("formed",false);assertEquals("incomplete",GameOperationsPanel.status(n,false));
        n=new CompoundTag();n.putBoolean("closed",false);assertEquals("open",GameOperationsPanel.status(n,false));
        n.putBoolean("closed",true);assertEquals("closed",GameOperationsPanel.status(n,false));
    }
}
