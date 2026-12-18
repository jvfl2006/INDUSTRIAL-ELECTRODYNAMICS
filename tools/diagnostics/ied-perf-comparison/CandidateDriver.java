package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;
import static org.junit.jupiter.api.Assertions.*;
final class ComparativeAuthorityDriver {
    private final NativeAuthoritySavedData a;
    private final ComparativeAuthorityBenchmarkTest.Fixture f;
    ComparativeAuthorityDriver(NativeAuthoritySavedData a,ComparativeAuthorityBenchmarkTest.Fixture f){this.a=a;this.f=f;}
    private boolean submit(long tick){return a.submitRuntimeAdvance(tick,128,true,frame->Map.of(),(frame,rf)->{});}
    long interval(long tick){
        long b=System.nanoTime();assertTrue(submit(tick),a::failure);
        ComparativeAuthorityBenchmarkTest.read(a,f);long active=System.nanoTime()-b,deadline=System.nanoTime()+60_000_000_000L;
        while(a.hasPending()){
            b=System.nanoTime();a.finishPending(false);active+=System.nanoTime()-b;
            assertTrue(a.healthy(),a::failure);
            if(a.hasPending()){assertTrue(System.nanoTime()<deadline,"Interval timeout");LockSupport.parkNanos(100_000);}
        }
        return active;
    }
    void phase(long tick,int phase){
        a.finishPending(false);
        if(phase==1)ComparativeAuthorityBenchmarkTest.read(a,f);
        if((phase==0&&a.offerCatchUp(tick))||(phase==1&&a.maySubmit(a.nextRuntimeTick(tick)))||(phase==2&&a.offerLateCatchUp(tick)))assertTrue(submit(a.nextRuntimeTick(tick)),a::failure);
    }
    long forcedWaits(){return a.asyncTiming().waits();}
    void drain(){a.finishPending(true);}
}
