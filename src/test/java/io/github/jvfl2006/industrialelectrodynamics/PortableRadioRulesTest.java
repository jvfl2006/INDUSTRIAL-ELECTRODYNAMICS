package io.github.jvfl2006.industrialelectrodynamics;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PortableRadioRulesTest {
    @Test void channelsMatchHbmAndReserveTheSpecialTestChannel(){
        for(String name:new String[]{"usina","planta/geradores","A:B-2","ied_remote_1"})
            assertTrue(PortableRadioRules.valid(name),name);
        for(String name:new String[]{"","2012-08-06","com espaco","abc;selfdestruct","x".repeat(49)})
            assertFalse(PortableRadioRules.valid(name),name);
        assertEquals("usina",PortableRadioRules.normalize("  usina "));
    }
    @Test void togglesBetweenNormalRedstoneLevels(){
        assertEquals(0,PortableRadioRules.signal(false));
        assertEquals(15,PortableRadioRules.signal(true));
    }
}
