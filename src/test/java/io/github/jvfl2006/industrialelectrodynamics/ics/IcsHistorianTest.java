package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IcsHistorianTest {
    private static final IcsSignalBus.Key KEY=new IcsSignalBus.Key("minecraft:overworld",123L,"rpm");
    private static IcsSignalBus.Reading at(long tick,double value){
        return new IcsSignalBus.Reading(tick,OptionalDouble.of(value),"rpm",IcsSignalBus.Quality.GOOD);
    }
    @Test void persistingOnlyOneGenuineReadingPerMinute(){
        var h=new IcsHistorian();
        assertTrue(h.record(KEY,at(5,10)));
        assertFalse(h.record(KEY,at(6,999)));
        assertFalse(h.record(KEY,at(1204,999)));
        assertTrue(h.record(KEY,at(1205,20)));
        assertEquals(2,h.latest(KEY,10).size());
        assertEquals(10.0,h.latest(KEY,2).get(0).value());
        assertEquals(20.0,h.latest(KEY,2).get(1).value());
    }
    @Test void staleInvalidAndNonFiniteSignalsMustNeverBeArchived(){
        var h=new IcsHistorian();
        assertFalse(h.record(KEY,new IcsSignalBus.Reading(10,OptionalDouble.empty(),"",IcsSignalBus.Quality.INVALID)));
        assertFalse(h.record(KEY,new IcsSignalBus.Reading(11,OptionalDouble.of(3),"",IcsSignalBus.Quality.STALE)));
        assertFalse(h.record(KEY,new IcsSignalBus.Reading(12,OptionalDouble.empty(),"",IcsSignalBus.Quality.OFFLINE)));
        assertEquals(0,h.tracks().size());
    }
    @Test void restoreNeverEnablesCorruptCheckpoint(){
        var h=new IcsHistorian();
        h.record(KEY,at(100,1));
        assertThrows(IllegalArgumentException.class,
                ()->h.restore(List.of(new IcsHistorian.Track(KEY,
                        List.of(new IcsHistorian.Sample(100,1,""),
                                new IcsHistorian.Sample(120,2,""))))));
        assertEquals(1,h.latest(KEY,10).size());
        assertThrows(IllegalArgumentException.class,()->h.latest(KEY,181));
    }
    @Test void capsTracksAndKeepsBoundedSerializedState(){
        var h=new IcsHistorian();
        for(int i=0;i<140;i++)h.record(
                new IcsSignalBus.Key("minecraft:overworld",i,"rpm"),at(0,i));
        assertEquals(IcsHistorian.MAX_TRACKS,h.tracks().size());
        assertEquals(0,h.latest(new IcsSignalBus.Key("minecraft:overworld",0,"rpm"),1).size());
        assertEquals(1,h.latest(new IcsSignalBus.Key("minecraft:overworld",139,"rpm"),1).size());
        var restored=new IcsHistorian();restored.restore(h.tracks());
        assertEquals(h.tracks(),restored.tracks());
    }
    @Test void threeHourPerSignalStorageIsHardBounded(){
        var h=new IcsHistorian();
        for(int i=0;i<205;i++)assertTrue(h.record(KEY,at(1200L*i,i)));
        assertEquals(IcsHistorian.MAX_PER_TRACK,h.latest(KEY,180).size());
        assertEquals(25.0,h.latest(KEY,180).get(0).value());
    }
}
