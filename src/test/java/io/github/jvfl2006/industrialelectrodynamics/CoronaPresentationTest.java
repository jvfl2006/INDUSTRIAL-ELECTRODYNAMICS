package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CoronaPresentationTest {
    @Test void heartbeatDoesNotRestartSoundAndMissingPacketFades(){
        assertEquals(1f,CoronaPresentation.fade(0));
        assertEquals(1f,CoronaPresentation.fade(8));
        assertEquals(1f,CoronaPresentation.fade(16));
        assertTrue(CoronaPresentation.gain(1,24)<CoronaPresentation.gain(1,8));
        assertEquals(0f,CoronaPresentation.gain(1,32));
        assertEquals(0f,CoronaPresentation.gain(0,0));
        assertEquals(0f,CoronaPresentation.intensity(Double.NaN));
    }
}
