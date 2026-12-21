package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IcsRorSamplesTest {
    @Test void onlyAdvertisedValEntriesReadAndNeverExecuteFunctions() {
        String[] info={"FUN:scram","FUN:selfdestruct","VAL:flux","VAL:columnheat", "VAL:flux"};
        AtomicInteger count=new AtomicInteger();
        var values=IcsRorSamples.sample(info,key->{
            assertTrue(key.startsWith("VAL:"));
            assertFalse(key.contains("selfdestruct"));
            count.incrementAndGet();
            return key.equals("VAL:flux")?"140.5":"735";
        });
        assertEquals(2,count.get());
        assertEquals(140.5,values.get("hbm_flux"));
        assertEquals(735.0,values.get("hbm_columnheat"));
    }

    @Test void badInputNeverTurnsIntoZeroOrInvalidMeasurement() {
        var samples=IcsRorSamples.sample(new String[]{
            "VAL:bad", "VAL:missing", "VAL:nan", "VAL:infinity","VAL:ordinary",
            "VAL:unexpected command", "FUN:fastflux", "VAL:"},name->{
            if(name.equals("VAL:bad"))return "not a number";
            if(name.equals("VAL:missing"))return null;
            if(name.equals("VAL:nan"))return "NaN";
            if(name.equals("VAL:infinity"))return "Infinity";
            return "42";
        });
        assertEquals(1,samples.size());
        assertEquals(42.0,samples.get("hbm_ordinary"));
    }

    @Test void noFunctionInfoProducesNoSamples() {
        assertTrue(IcsRorSamples.sample(null,name->"17").isEmpty());
        assertTrue(IcsRorSamples.sample(new String[]{"FUN:setcontrol"},name->{
            fail("Function must never be executed");
            return "1";
        }).isEmpty());
    }

    @Test void samplingBoundedUnderMaliciousInformationFlood() {
        String[] information=new String[10000];
        for(int i=0;i<information.length;i++)information[i]="VAL:s"+i;
        AtomicInteger count=new AtomicInteger();
        var readings=IcsRorSamples.sample(information,name->{
            count.incrementAndGet();
            return "1";
        });
        assertEquals(IcsRorSamples.MAX_VALUES,readings.size());
        assertTrue(count.get()<=IcsRorSamples.MAX_VALUES);
    }
    @Test void caseSensitiveAdvertisedGettersAndBooleanStates(){
        var values=IcsRorSamples.typed(new String[]{"VAL:burnRate","VAL:active","VAL:state","FUN:ignored"},key->switch(key){
            case "VAL:burnRate" -> "87.5";
            case "VAL:active" -> "true";
            case "VAL:state" -> "off";
            default -> null;
        });
        assertEquals(87.5,values.get("hbm_burnrate").value());
        assertEquals(new IcsRorSamples.Sample(1,"bool"),values.get("hbm_active"));
        assertEquals(new IcsRorSamples.Sample(0,"bool"),values.get("hbm_state"));
        assertEquals(3,values.size());
    }
    @Test void normalizedFallbackAndTextStatesRemainUnavailable(){
        var values=IcsRorSamples.typed(new String[]{"VAL:MixedCase","VAL:recipe"},key->key.equals("VAL:mixedcase")?"12":"unknown");
        assertEquals(12,values.get("hbm_mixedcase").value());
        assertFalse(values.containsKey("hbm_recipe"));
    }
}
