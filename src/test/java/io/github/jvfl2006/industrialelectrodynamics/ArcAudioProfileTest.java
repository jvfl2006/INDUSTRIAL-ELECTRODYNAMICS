package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ArcAudioProfileTest {
    @Test void energyRemainsDistinguishableBeyondVisualClamp(){
        assertTrue(ArcAudioProfile.strength(100000)>ArcAudioProfile.strength(10000));
        assertTrue(ArcAudioProfile.strength(10000)>ArcAudioProfile.strength(1000));
        assertEquals(0,ArcAudioProfile.strength(Double.NaN));assertEquals(0,ArcAudioProfile.strength(-10));
    }
    @Test void strongNearbyArcDucksWithoutMutingAndRecovers(){
        assertEquals(0,ArcAudioProfile.duckTarget(1,0));assertEquals(0,ArcAudioProfile.duckTarget(1e6,48));
        float target=ArcAudioProfile.duckTarget(1e6,0),v=ArcAudioProfile.envelope(0,target);assertTrue(v>.9);
        assertTrue(ArcAudioProfile.gain(v,.2f)>=.199f);assertTrue(ArcAudioProfile.gain(v,.2f)<.3f);
        for(int i=0;i<40;i++)v=ArcAudioProfile.envelope(v,0);
        assertEquals(0,v);assertEquals(1,ArcAudioProfile.gain(v,.2f));
    }
    @Test void simultaneousVoicesAreBoundedAndOnsetsDoNotMachineGun(){
        assertTrue(ArcAudioProfile.limit(.9f,6)<ArcAudioProfile.limit(.9f,1));
        assertFalse(ArcAudioProfile.onset(9,10));assertTrue(ArcAudioProfile.onset(9,12));
        assertFalse(ArcAudioProfile.canStrike(8,12));assertTrue(ArcAudioProfile.canStrike(8,13));
    }
}
