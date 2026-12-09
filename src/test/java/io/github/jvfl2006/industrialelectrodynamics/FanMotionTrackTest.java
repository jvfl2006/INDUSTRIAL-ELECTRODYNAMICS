package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class FanMotionTrackTest {
    @Test void fanChangesSpeedAndStopsWithoutSnapping(){
        var track=new FanMotionTrack();
        track.tick(1);assertEquals(0f,track.angle(0),1e-5f);assertEquals(6f,track.angle(.5f),1e-5f);
        assertEquals(12f,track.angle(1),1e-5f);
        track.tick(3);assertEquals(12f,track.angle(0),1e-5f);assertEquals(48f,track.angle(1),1e-5f);
        track.tick(0);assertEquals(48f,track.angle(0),1e-5f);assertEquals(48f,track.angle(1),1e-5f);
        track.tick(2);assertEquals(48f,track.angle(0),1e-5f);assertEquals(72f,track.angle(1),1e-5f);
    }
    @Test void wrapPreservesPhysicalAngleAndClampsPartial(){
        var track=new FanMotionTrack();
        for(int i=0;i<10;i++)track.tick(3);
        assertEquals(324f,track.angle(-1),1e-5f);assertEquals(360f,track.angle(2),1e-5f);
        track.tick(1);assertEquals(0f,track.angle(0),1e-5f);assertEquals(12f,track.angle(1),1e-5f);
        assertThrows(IllegalArgumentException.class,()->track.tick(4));
    }
}
