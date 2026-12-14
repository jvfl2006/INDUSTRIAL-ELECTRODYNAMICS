package io.github.jvfl2006.industrialelectrodynamics.ics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IcsRadioNumberTest {
    @Test void validNumericBroadcastPreservesOriginalSourceTick(){
        var sample=IcsRadioNumber.decode(120,119,"3.14159");
        assertNotNull(sample);
        assertEquals(119,sample.tick());
        assertEquals(3.14159,sample.value());
    }
    @Test void staleFutureOrMissingSignalsNeverLookGood(){
        assertNull(IcsRadioNumber.decode(100,59,"10"));
        assertNull(IcsRadioNumber.decode(100,101,"10"));
        assertNull(IcsRadioNumber.decode(100,-1,"10"));
        assertNull(IcsRadioNumber.decode(100,99,null));
        assertNull(IcsRadioNumber.decode(100,99,""));
        assertNull(IcsRadioNumber.decode(100,99,"DATA|UNKNOWN"));
    }
    @Test void unsafeStringsOrNonFiniteNumbersAreRejected(){
        assertNull(IcsRadioNumber.decode(100,100,"selfdestruct"));
        assertNull(IcsRadioNumber.decode(100,100,"NaN"));
        assertNull(IcsRadioNumber.decode(100,100,"Infinity"));
        assertNull(IcsRadioNumber.decode(100,100,"1e309"));
        assertNull(IcsRadioNumber.decode(100,100,"9".repeat(1000)));
        assertNull(IcsRadioNumber.decode(100,100,new Object(){
            @Override public String toString(){throw new IllegalStateException("malicious");}
        }));
    }
}
