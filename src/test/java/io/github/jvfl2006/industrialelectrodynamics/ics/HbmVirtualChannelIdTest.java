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
        assertEquals(x,HbmVirtualChannelId.of(a,name));
        assertNotEquals(x,HbmVirtualChannelId.of(b,name));
        assertNotEquals(x,HbmVirtualChannelId.of(a,"different"));
        assertTrue(x.matches("iedv\\.[a-f0-9]{24}"));
        assertTrue(HbmVirtualChannelId.reserved(x));
        assertFalse(HbmVirtualChannelId.reserved("ordinary-hbm-channel"));
        assertFalse(HbmVirtualChannelId.reserved(null));
    }
}
