package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;

class Renewed3IntervalArbitrationTest {
    private static void waitForAccepted(NativeAuthoritySavedData o,long target)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
        while(o.totalTicks()<target&&System.nanoTime()<deadline){o.finishPending(false);Thread.sleep(5);}
        assertEquals(target,o.totalTicks(),"exactly one numerical interval must be accepted");
    }
    private static void hold(CountDownLatch release){
        try{if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("test release deadline");}
        catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
    }
    @Test void reservedIntervalActuallySolvesWhileOldWorkerIsStillHeld()throws Exception{
        try(var o=owner()){
            var old=o.grid();var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
            var finished=new CountDownLatch(1);var rejections=new AtomicInteger();var accepted=new AtomicInteger();
            long ticks=o.totalTicks();double before=energy(o);
            assertTrue(o.queueEdit(g->{entered.countDown();try{hold(release);g.removeDevice(id(2));}finally{finished.countDown();}},
                e->{assertNotNull(e);rejections.incrementAndGet();}));
            try{
                o.finishPending(false);assertTrue(entered.await(2,TimeUnit.SECONDS));
                assertTrue(o.submitRuntimeAdvance(2,32,true,f->Map.of(),(f,r)->accepted.incrementAndGet()));
                assertFalse(o.submitRuntimeAdvance(2,32,true,f->Map.of(),(f,r)->fail("duplicate accepted")));
                assertEquals(ticks,o.totalTicks());assertEquals(before,energy(o));
                waitForAccepted(o,ticks+1);
                assertEquals(1,release.getCount());assertEquals(1,finished.getCount());
                assertEquals(1,rejections.get());assertEquals(1,accepted.get());assertNotSame(old,o.grid());
                assertTrue(energy(o)>before);assertTrue(o.grid().deviceSpec(id(2)).isPresent());
                release.countDown();assertTrue(finished.await(2,TimeUnit.SECONDS));
                assertTrue(o.grid().deviceSpec(id(2)).isPresent());
                long next=o.totalTicks();assertTrue(advance(o,3));assertEquals(next+1,o.totalTicks());
            }finally{release.countDown();}
        }
    }
    @Test void fastEditCommitsBeforeReservedIntervalWithoutRollback()throws Exception{
        try(var o=owner()){
            var old=o.grid();var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
            var success=new AtomicInteger();long ticks=o.totalTicks();
            assertTrue(o.queueEdit(g->{entered.countDown();hold(release);g.configureResistor(id(2),200);},
                e->{assertNull(e);success.incrementAndGet();}));
            try{
                o.finishPending(false);assertTrue(entered.await(2,TimeUnit.SECONDS));
                assertTrue(o.submitRuntimeAdvance(2,32,true,f->Map.of(),(f,r)->{}));
                release.countDown();o.finishPending(true);
                assertEquals(ticks+1,o.totalTicks());assertEquals(1,success.get());assertSame(old,o.grid());
                assertEquals(200,o.grid().deviceState(id(2)).getCompound("IEDDevice").getDouble("resistance"));
            }finally{release.countDown();}
        }
    }
    @Test void worldClockArbitrationRecoversBeforePreparingNewRuntimeInputs()throws Exception{
        try(var o=owner()){
            var release=new CountDownLatch(1);var entered=new CountDownLatch(1);var rejected=new AtomicInteger();
            var old=o.grid();double before=energy(o);
            assertTrue(o.queueEdit(g->{entered.countDown();hold(release);},e->{assertNotNull(e);rejected.incrementAndGet();}));
            try{
                o.finishPendingForWorldClock(3);assertTrue(entered.await(2,TimeUnit.SECONDS));
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
                while(o.editing()&&System.nanoTime()<deadline){o.finishPendingForWorldClock(3);Thread.sleep(5);}
                assertFalse(o.hasPending());assertNotSame(old,o.grid());assertEquals(1,rejected.get());
                assertTrue(o.maySubmit(o.nextRuntimeTick(3)));assertTrue(advance(o,2));assertTrue(energy(o)>before);
            }finally{release.countDown();}
        }
    }
    @Test void retiredEditBudgetBackpressuresOnlyNewEdits()throws Exception{
        var releases=new ArrayList<CountDownLatch>();
        try(var o=owner()){
            try{
                for(int i=0;i<4;i++){
                    var release=new CountDownLatch(1);var entered=new CountDownLatch(1);releases.add(release);
                    assertTrue(o.queueEdit(g->{entered.countDown();hold(release);},e->assertNotNull(e)));
                    o.finishPending(false);assertTrue(entered.await(2,TimeUnit.SECONDS));
                    long tick=i+2;long before=o.totalTicks();
                    assertTrue(o.submitRuntimeAdvance(tick,32,true,f->Map.of(),(f,r)->{}));
                    waitForAccepted(o,before+1);
                }
                assertFalse(o.queueEdit(g->fail("must not run when retirement budget exhausted"),e->{}));
                double before=energy(o);assertTrue(advance(o,6));assertTrue(energy(o)>before);
            }finally{for(var release:releases)release.countDown();}
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
            boolean admitted=false;
            while(!admitted&&System.nanoTime()<deadline){admitted=o.queueEdit(g->{},e->assertNull(e));if(!admitted)Thread.sleep(5);}
            assertTrue(admitted,"edit admission must recover when retired owners terminate");o.finishPending(true);
        }
    }
}
