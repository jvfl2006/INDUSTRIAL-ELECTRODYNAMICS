package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HbmVirtualChannelIdTest {
    @Test void originalReceiverUnderstandsIntegralValues(){
        assertEquals("0",HbmVirtualChannelId.wireValue(0));
        assertEquals("15",HbmVirtualChannelId.wireValue(15));
        assertEquals("-23",HbmVirtualChannelId.wireValue(-23));
        assertEquals("12.25",HbmVirtualChannelId.wireValue(12.25));
        assertNull(HbmVirtualChannelId.wireValue(Double.NaN));
        assertNull(HbmVirtualChannelId.wireValue(Double.POSITIVE_INFINITY));
    }
    @Test void stableShortOwnerScopedAliases(){
        UUID a=new UUID(1,2),b=new UUID(3,4);
        String name="ABCDEFGHIJKLMNOPQRSTUV0123456789";
        String x=HbmVirtualChannelId.of(a,name);
        String c=HbmVirtualChannelId.controlOf(a,name);
        assertEquals(x,HbmVirtualChannelId.of(a,name));
        assertEquals(c,HbmVirtualChannelId.controlOf(a,name));
        assertNotEquals(x,HbmVirtualChannelId.of(b,name));
        assertNotEquals(c,HbmVirtualChannelId.controlOf(b,name));
        assertNotEquals(x,HbmVirtualChannelId.of(a,"different"));
        assertNotEquals(x,c);
        assertTrue(x.matches("iedv\\.[a-f0-9]{24}"));
        assertTrue(c.matches("iedc\\.[a-f0-9]{24}"));
        assertTrue(HbmVirtualChannelId.reserved(x));
        assertFalse(HbmVirtualChannelId.reserved(c));
        assertTrue(HbmVirtualChannelId.reservedControl(c));
        assertFalse(HbmVirtualChannelId.reservedControl(x));
        assertTrue(HbmVirtualChannelId.anyReserved(x));
        assertTrue(HbmVirtualChannelId.anyReserved(c));
        assertFalse(HbmVirtualChannelId.anyReserved("ordinary-hbm-channel"));
        assertFalse(HbmVirtualChannelId.anyReserved(null));
    }
}
