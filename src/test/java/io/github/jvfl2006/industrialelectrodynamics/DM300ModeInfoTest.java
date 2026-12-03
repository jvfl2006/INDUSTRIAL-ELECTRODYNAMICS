package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class DM300ModeInfoTest {
    @Test void modeSpecificConnectionsAndRatings(){
        assertEquals(DM300ModeInfo.Connection.PROBES,DM300ModeInfo.connection(DM300Mode.HZ));
        assertEquals(DM300ModeInfo.Connection.CLAMP,DM300ModeInfo.connection(DM300Mode.HZ_I));
        assertEquals(DM300ModeInfo.Connection.SERIES,DM300ModeInfo.connection(DM300Mode.SHUNT_AC));
        assertEquals(DM300ModeInfo.Connection.BOTH,DM300ModeInfo.connection(DM300Mode.WATTS));
        assertEquals("",DM300ModeInfo.rating(DM300Mode.INRUSH));
        assertEquals("20 A",DM300ModeInfo.rating(DM300Mode.SHUNT_DC));
    }
    @Test void localizationKeysUnique(){var keys=new HashSet<String>();for(var m:DM300Mode.values())assertTrue(keys.add(DM300ModeInfo.titleKey(m)));}
}
