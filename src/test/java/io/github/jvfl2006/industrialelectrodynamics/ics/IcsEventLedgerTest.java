package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.List;
import java.util.OptionalDouble;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IcsEventLedgerTest {
    private static final String PANEL="10000000-0000-4000-8000-000000000001";
    private static IcsEventLedger.Event add(IcsEventLedger ledger,long tick){
        return ledger.append(tick,PANEL,10,20,"rpm",IcsAlarmLatch.Direction.HIGH,
                IcsEventLedger.Kind.ACTIVATED,OptionalDouble.of(1520.0));
    }

    @Test void boundedLogRetainsMonotonicSequenceAndReportsEvictions(){
        var log=new IcsEventLedger();
        for(int i=0;i<1100;i++)add(log,i);
        assertEquals(1024,log.size());
        assertEquals(1100,log.lastSequence());
        assertEquals(76,log.discarded());
        assertEquals(77,log.latest(1024).get(0).sequence());
        assertEquals(1100,log.latest(1).get(0).sequence());
        assertEquals(4,log.after(1096,16).size());
    }

    @Test void restartsRetainExactHistoryAndSequenceCounter(){
        var log=new IcsEventLedger();
        add(log,42);add(log,48);
        var saved=log.latest(1024);
        var restored=new IcsEventLedger();
        restored.restore(saved,log.lastSequence(),log.discarded());
        assertEquals(saved,restored.latest(1024));
        assertEquals(3,add(restored,54).sequence());
        assertEquals(2,restored.after(1,10).size());
    }

    @Test void rejectsCorruptOutOfOrderCheckpointWithoutReplacingState(){
        var ledger=new IcsEventLedger();
        add(ledger,10);
        var e=ledger.latest(1).get(0);
        assertThrows(IllegalArgumentException.class,()->ledger.restore(List.of(e,e),2,0));
        assertEquals(1,ledger.size());
        assertEquals(1,ledger.lastSequence());
        assertThrows(IllegalArgumentException.class,()->ledger.after(-1,12));
        assertThrows(IllegalArgumentException.class,()->ledger.latest(1025));
    }

    @Test void missingReadingsRemainAbsentRatherThanFakeZero(){
        var ledger=new IcsEventLedger();
        ledger.append(42,PANEL,10,20,"voltage",IcsAlarmLatch.Direction.LOW,
                IcsEventLedger.Kind.ACKNOWLEDGED,OptionalDouble.empty());
        assertTrue(ledger.latest(1).get(0).value().isEmpty());
        assertThrows(IllegalArgumentException.class,()->ledger.append(43,PANEL,10,20,"voltage",
                IcsAlarmLatch.Direction.LOW,IcsEventLedger.Kind.CLEARED,
                OptionalDouble.of(Double.NaN)));
    }
}
