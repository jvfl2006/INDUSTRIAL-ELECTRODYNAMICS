package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.energy;

/** Corrected independent oracle for the ten unchanged historical blocked-worker
 * scenarios. Their original harness requests the same tick twice after a
 * successful admission. Preserve that historical file byte-for-byte. */
class Renewed3BlockedWorkerProfilesTest {
    @ParameterizedTest @ValueSource(ints={0,1,2,3,4,5,6,7,8,9})
    void heldWorkerCannotPreventRealIndependentEnergyOrIntegrateSameTickTwice(int scenario)throws Exception{
        int profile=scenario/2,phase=scenario%2;
        try(var o=RenewedChaos1250Test.owner(profile)){
            if(phase==1)assertTrue(ReliabilityExpandedAuditTest.advance(o,2));
            long tick=phase+2,acceptedBefore=o.totalTicks();
            double before=energy(o);
            var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
            var rejected=new AtomicInteger();var published=new AtomicInteger();
            assertTrue(o.queueEdit(g->{entered.countDown();try{
                if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("fixture deadline");
                g.removeDevice(ReliabilityExpandedAuditTest.id(2));
            }catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}},e->{
                assertNotNull(e);rejected.incrementAndGet();
            }));
            try{
                o.finishPending(false);assertTrue(entered.await(2,TimeUnit.SECONDS));
                assertTrue(o.submitRuntimeAdvance(tick,32,true,f->Map.of(),(f,r)->published.incrementAndGet()));
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
                while(o.totalTicks()==acceptedBefore&&System.nanoTime()<deadline){o.finishPending(false);Thread.sleep(5);}
                assertEquals(acceptedBefore+1,o.totalTicks());
                assertEquals(1,release.getCount(),"old worker still blocked");
                assertTrue(energy(o)>before,"healthy control did not advance");
                assertEquals(1,rejected.get());assertEquals(1,published.get());
                double delivered=energy(o);
                assertFalse(o.submitRuntimeAdvance(tick,32,true,f->Map.of(),(f,r)->fail("duplicate tick")));
                assertEquals(delivered,energy(o));assertEquals(acceptedBefore+1,o.totalTicks());
                assertTrue(ReliabilityExpandedAuditTest.advance(o,tick+1));assertTrue(energy(o)>delivered);
                assertEquals(acceptedBefore+2,o.totalTicks());assertFalse(o.grid().suspended(ReliabilityExpandedAuditTest.id(3)));
            }finally{release.countDown();}
        }
    }
}
