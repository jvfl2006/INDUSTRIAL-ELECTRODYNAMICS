package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TransformerAcousticsTest {
    @Test void silenceWithoutAcOrWithInvalidReadings(){
        assertEquals(0f,TransformerAcoustics.tone(0,1,100,32,false).volume());
        assertEquals(0f,TransformerAcoustics.tone(60,0,100,32,false).volume());
        assertEquals(0f,TransformerAcoustics.tone(Double.NaN,1,0,1,false).volume());
        assertEquals(0d,TransformerAcoustics.acRms(120,120),1e-9);
        assertEquals(120d,TransformerAcoustics.acRms(120,0),1e-9);
    }
    @Test void loadVolumeFrequencyAndSaturationAffectSound(){
        var idle=TransformerAcoustics.tone(60,.6,0,20,false);
        var loaded=TransformerAcoustics.tone(60,.6,150,20,false);
        assertTrue(idle.volume()>0);
        assertTrue(loaded.volume()>idle.volume());
        assertTrue(TransformerAcoustics.tone(60,.6,0,100,false).volume()>idle.volume());
        assertEquals(1f,idle.pitch());
        assertEquals(50f/60f,TransformerAcoustics.tone(50,.6,0,20,false).pitch(),1e-6f);
        assertTrue(TransformerAcoustics.tone(60,1.5,150,20,true).roughness()>idle.roughness());
        assertTrue(TransformerAcoustics.tone(60,1e20,1e20,100000,true).volume()<=1);
    }
}
