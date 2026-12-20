package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;

class DeepNumericalContainmentTest {
    static void five(EmbeddedPermanentGrid g){
        var ds=new ArrayList<EmbeddedPermanentGrid.Device>();
        var cs=new ArrayList<EmbeddedPermanentGrid.Cable>();
        for(int i=0;i<5;i++){
            long a=1+2*i,b=a+1;
            ds.add(source(a,20*i));ds.add(resistor(b,20*i+4));
            cs.add(cable(101+2*i,a,0,b,0,.25));cs.add(cable(102+2*i,a,1,b,1,.25));
        }
        g.importAll(ds,cs);
        assertEquals(5,g.status().islands());
    }
    static double joules(CompoundTag cp,long n){
        for(var t:cp.getList("Devices",10)){
            var d=(CompoundTag)t;
            if(d.getUUID("Id").equals(id(n)))return d.getCompound("State").getCompound("IEDSource").getDouble("DeliveredJ");
        }
        throw new AssertionError("missing source "+n);
    }
    static ElectricalNetwork network(EmbeddedPermanentGrid g,long n){
        return (ElectricalNetwork)field(((Map<?,?>)field(g,"byDevice")).get(id(n)),"network");
    }
    static void hook(ElectricalNetwork net,java.util.function.Consumer<IResidualAdder> action){
        int stamp=net.getStamp();
        net.innerHooks.add(new ISolverHook(){
            public Collection<IElectricNode> coupledNodes(){return List.of();}
            public void addResidual(IResidualAdder r){if(net.getStamp()>=stamp+2)action.accept(r);}
        });
    }
    static boolean poll(NativeAuthoritySavedData o,long ticks,long ms)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(ms);
        while(o.totalTicks()<ticks&&System.nanoTime()<deadline){o.finishPending(false);Thread.sleep(5);}
        return o.totalTicks()>=ticks;
    }
    @ParameterizedTest @ValueSource(ints={1,2,4})
    void actualNumericalThreadsHeldNotOnlyEditWorker(int damaged)throws Exception{
        try(var o=new NativeAuthoritySavedData()){
            try(var g=new EmbeddedPermanentGrid(4)){five(g);o.commit(g.save(),id(500),0);}
            assertTrue(advance(o,1));
            long initial=o.totalTicks();
            double before=joules(o.checkpoint(),9);
            assertTrue(before>0);
            var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
            var threads=ConcurrentHashMap.<Thread>newKeySet();
            var published=new AtomicInteger();
            assertTrue(o.queueEdit(g->{
                for(int n=0;n<damaged;n++)hook(network(g,1+2*n),r->{
                    threads.add(Thread.currentThread());entered.countDown();
                    try{if(!release.await(20,TimeUnit.SECONDS))throw new IllegalStateException("fixture escape deadline");}
                    catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
                });
            },e->{if(e!=null)throw new AssertionError(e);}));
            o.finishPending(true);
            boolean timely=false,afterWatchdog=false,lateSafe=false;
            try{
                assertTrue(o.submitRuntimeAdvance(2,32,true,f->Map.of(),(f,r)->published.incrementAndGet()));
                assertTrue(entered.await(3,TimeUnit.SECONDS),"hook never executed");
                assertTrue(threads.stream().allMatch(t->t.getName().equals("IED-island-worker")),"not real numerical worker: "+threads);
                timely=poll(o,initial+1,1000);
                double at1=joules(o.checkpoint(),9);
                System.out.println("IED_DEEP|HELD|damaged="+damaged+"|blockedThreads="+threads.size()+"|accepted="+timely+"|before="+before+"|after1s="+at1+"|published="+published.get()+"|stillHeld="+release.getCount());
                // Even on failure, observe eventual watchdog escape and verify stale publication.
                if(!timely){
                    poll(o,initial+1,5400);
                    assertTrue(o.healthy(),o.failure());
                    assertTrue(o.submitRuntimeAdvance(3,32,true,f->Map.of(),(f,r)->published.incrementAndGet()),"replacement interval admission");
                    afterWatchdog=poll(o,initial+1,2500)&&joules(o.checkpoint(),9)>before;
                }else afterWatchdog=at1>before;
                double accepted=joules(o.checkpoint(),9);long acceptedTicks=o.totalTicks();int callbacks=published.get();
                release.countDown();
                for(int k=0;k<40;k++){o.finishPending(false);Thread.sleep(5);}
                lateSafe=acceptedTicks==o.totalTicks()&&callbacks==published.get()&&accepted==joules(o.checkpoint(),9);
                System.out.println("IED_DEEP|RECOVERY|damaged="+damaged+"|progressWhileHeldAfterWatchdog="+afterWatchdog+"|lateResultFenced="+lateSafe+"|J="+accepted+"|ticks="+acceptedTicks);
                assertTrue(afterWatchdog,"control failed even after watchdog");
                assertTrue(lateSafe,"late numerical result changed accepted frame");
                assertTrue(timely&&at1>before,"independent healthy island could not publish energy within 1 second while actual numerical worker blocked");
            }finally{release.countDown();}
        }
    }
    @ParameterizedTest @ValueSource(strings={"nan","infinity","exception","linkage","simultaneous"})
    void fiveIslandsFiniteFaults(String type){
        try(var g=new EmbeddedPermanentGrid(4)){
            five(g);for(int t=0;t<5;t++)g.tick(t,32);
            var before=g.save();var fired=new AtomicInteger();
            try(var clean=EmbeddedPermanentGrid.restore(before)){
                for(int n=0;n<(type.equals("simultaneous")?4:1);n++){
                    hook(network(g,1+2*n),r->{
                        fired.incrementAndGet();
                        switch(type){
                            case "exception" -> throw new ArithmeticException("test fault");
                            case "linkage" -> throw new LinkageError("test fault");
                            case "infinity" -> r.add(0,Double.POSITIVE_INFINITY);
                            default -> r.add(0,Double.NaN);
                        }
                    });
                }
                g.tick(5,32);clean.tick(5,32);
                assertTrue(fired.get()>0);
                for(int t=6;t<10;t++){g.tick(t,32);clean.tick(t,32);}
                var actual=g.save();var expected=clean.save();
                double a=joules(actual,9),e=joules(expected,9);
                System.out.println("IED_DEEP|FINITE|"+type+"|injections="+fired.get()+"|controlJ="+a+"|referenceJ="+e+"|suspensions="+g.suspendedIslandCount());
                assertEquals(e,a,Math.max(1e-7,Math.abs(e)*.005));
                assertTrue(a>joules(before,9));assertFalse(g.suspended(id(9)));
                assertEquals(0,g.suspendedIslandCount());
                for(int i=0;i<5;i++)assertTrue(Double.isFinite(joules(actual,1+2*i)));
            }
        }
    }
    @Test void sixSuccessiveRetiredNumericalGenerationsMustNotAccumulateUnbounded()throws Exception{
        var releases=new ArrayList<CountDownLatch>();
        var oldThreads=ConcurrentHashMap.<Thread>newKeySet();
        int peak=0,completed=0;
        try(var o=new NativeAuthoritySavedData()){
            try(var g=new EmbeddedPermanentGrid(4)){five(g);o.commit(g.save(),id(500),0);}
            assertTrue(advance(o,1));long tick=2;
            try{
                for(int attempt=0;attempt<6;attempt++){
                    final var release=new CountDownLatch(1);releases.add(release);
                    var entered=new CountDownLatch(1);long beforeTicks=o.totalTicks();double before=joules(o.checkpoint(),9);
                    if(!o.queueEdit(g->hook(network(g,1),r->{
                        oldThreads.add(Thread.currentThread());entered.countDown();
                        try{if(!release.await(90,TimeUnit.SECONDS))throw new IllegalStateException("fixture release deadline");}
                        catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
                    }),e->{if(e!=null)throw new AssertionError(e);})){
                        assertTrue(advance(o,tick++));assertTrue(joules(o.checkpoint(),9)>before);break;
                    }
                    o.finishPending(true);
                    assertTrue(o.submitRuntimeAdvance(tick++,32,true,f->Map.of(),(f,r)->{}));
                    assertTrue(entered.await(3,TimeUnit.SECONDS));
                    boolean timely=poll(o,beforeTicks+1,1000);
                    if(!timely){
                        poll(o,beforeTicks+1,5400);
                        assertTrue(o.healthy(),o.failure());
                        assertTrue(o.submitRuntimeAdvance(tick++,32,true,f->Map.of(),(f,r)->{}));
                        assertTrue(poll(o,beforeTicks+1,2500));
                    }
                    assertTrue(joules(o.checkpoint(),9)>before);
                    int held=(int)oldThreads.stream().filter(Thread::isAlive).count();
                    peak=Math.max(peak,held);completed++;
                    System.out.println("IED_DEEP|RESOURCE|generation="+completed+"|oldNumericalThreadsAlive="+held+"|controlJ="+joules(o.checkpoint(),9)+"|timely="+timely);
                }
            }finally{for(var release:releases)release.countDown();}
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
            while(oldThreads.stream().anyMatch(Thread::isAlive)&&System.nanoTime()<deadline)Thread.sleep(10);
            System.out.println("IED_DEEP|RESOURCE_END|attempts="+completed+"|peakHeld="+peak+"|remaining="+oldThreads.stream().filter(Thread::isAlive).count());
            assertTrue(peak<=4,"provisional four-retired-owner bound exceeded by numerical worker generations");
        }finally{for(var release:releases)release.countDown();}
    }

    @Test void revokedThirdIslandPreservesCheckpointAndRetriesWhileRetiredTaskHeld()throws Exception{
        try(var o=new NativeAuthoritySavedData()){
            try(var g=new EmbeddedPermanentGrid(4)){five(g);o.commit(g.save(),id(500),0);}
            assertTrue(advance(o,1));
            var before=o.checkpoint();var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
            assertTrue(o.queueEdit(g->hook(network(g,5),r->{
                entered.countDown();try{if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("fixture deadline");}
                catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
            }),e->{if(e!=null)throw new AssertionError(e);}));
            o.finishPending(true);
            try{
                long count=o.totalTicks();
                assertTrue(o.submitRuntimeAdvance(2,32,true,f->Map.of(),(f,r)->{}));
                assertTrue(entered.await(2,TimeUnit.SECONDS));assertTrue(poll(o,count+1,1000));
                var accepted=o.checkpoint();assertEquals(joules(before,5),joules(accepted,5),1e-12);
                assertTrue(o.grid().suspended(id(5)));assertEquals(1,o.grid().retiredNumericalCount());
                try(var clean=EmbeddedPermanentGrid.restore(before)){
                    clean.tick(2,32);var expected=clean.save();
                    for(long id:new long[]{1,3,7,9})assertEquals(joules(expected,id),joules(accepted,id),1e-6);
                }
                assertTrue(advance(o,3));assertFalse(o.grid().suspended(id(5)));
                var recovered=o.checkpoint();assertTrue(joules(recovered,5)>joules(accepted,5));
                assertEquals(1,release.getCount());release.countDown();
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
                while(o.grid().retiredNumericalCount()!=0&&System.nanoTime()<deadline)Thread.sleep(5);
                assertEquals(0,o.grid().retiredNumericalCount());assertEquals(recovered,o.checkpoint());
                System.out.println("IED_DEEP|EXACT_LOCAL_RETRY|healthy_reference_match=true|retired_result_fenced=true");
            }finally{release.countDown();}
        }
    }
    @Test void watchedThirdIslandKeepsHealthyVoltageSamplesWhileNumericalTaskHeld()throws Exception{
        try(var o=new NativeAuthoritySavedData()){
            try(var g=new EmbeddedPermanentGrid(4)){five(g);o.commit(g.save(),id(500),0);}
            assertTrue(advance(o,1));
            var watched=new ArrayList<EmbeddedPermanentGrid.Terminal>();
            for(int n=1;n<=10;n++)for(int t=0;t<2;t++)watched.add(new EmbeddedPermanentGrid.Terminal(id(n),t));
            var before=o.checkpoint();var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
            assertTrue(o.queueEdit(g->{g.monitorEffectTerminals(watched);hook(network(g,5),r->{
                entered.countDown();try{if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("fixture deadline");}
                catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
            });},e->{if(e!=null)throw new AssertionError(e);}));
            o.finishPending(true);
            try{
                long count=o.totalTicks();
                assertTrue(o.submitRuntimeAdvance(2,32,true,f->Map.of(),(f,r)->{}));
                assertTrue(entered.await(2,TimeUnit.SECONDS));assertTrue(poll(o,count+1,1000));
                var accepted=o.checkpoint();assertEquals(joules(before,5),joules(accepted,5),1e-12);
                assertTrue(o.grid().suspended(id(5)));assertEquals(1,o.grid().retiredNumericalCount());
                try(var clean=EmbeddedPermanentGrid.restore(before)){
                    clean.monitorEffectTerminals(watched);clean.tick(2,32);var expected=clean.save();
                    for(long n:new long[]{1,3,7,9}){
                        assertEquals(joules(expected,n),joules(accepted,n),1e-6);
                        var a=new EmbeddedPermanentGrid.Terminal(id(n),0);var b=new EmbeddedPermanentGrid.Terminal(id(n),1);
                        assertEquals(clean.effectPeak(a,b).orElseThrow(),o.grid().effectPeak(a,b).orElseThrow(),1e-6);
                    }
                }
                assertTrue(advance(o,3));assertFalse(o.grid().suspended(id(5)));
                var recovered=o.checkpoint();assertTrue(joules(recovered,5)>joules(accepted,5));
                assertEquals(1,release.getCount());release.countDown();
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
                while(o.grid().retiredNumericalCount()!=0&&System.nanoTime()<deadline)Thread.sleep(5);
                assertEquals(0,o.grid().retiredNumericalCount());assertEquals(recovered,o.checkpoint());
                System.out.println("IED_DEEP|WATCHED_LOCAL_RETRY|healthy_reference_match=true|retired_result_fenced=true");
            }finally{release.countDown();}
        }
    }
    @Test void actualSingularJacobianInThirdIsland(){
        try(var g=new EmbeddedPermanentGrid(4)){
            five(g);for(int t=0;t<5;t++)g.tick(t,32);
            var before=g.save();var fired=new AtomicInteger();
            try(var clean=EmbeddedPermanentGrid.restore(before)){
                var net=network(g,5);int stamp=net.getStamp();
                net.innerHooks.add(new ISolverHook(){
                    public Collection<IElectricNode> coupledNodes(){return List.of();}
                    public void startIteration(int iteration){
                        if(net.getStamp()>=stamp+2){
                            var matrix=(DynamicallyTypedMatrix)field(field(net,"mna"),"Jacobian");
                            matrix.denseZero();matrix.markRefactorize();fired.incrementAndGet();
                        }
                    }
                    public void addResidual(IResidualAdder r){if(net.getStamp()>=stamp+2)r.add(0,1e3);}
                });
                g.tick(5,32);clean.tick(5,32);
                assertTrue(fired.get()>0,"singular matrix injection not executed");
                for(int t=6;t<10;t++){g.tick(t,32);clean.tick(t,32);}
                var actual=g.save();var expected=clean.save();
                double a=joules(actual,9),e=joules(expected,9);
                System.out.println("IED_DEEP|SINGULAR|zeroJacobian="+fired.get()+"|controlJ="+a+"|referenceJ="+e+"|suspensions="+g.suspendedIslandCount());
                assertEquals(e,a,Math.max(1e-7,Math.abs(e)*.005));
                assertTrue(a>joules(before,9));assertEquals(0,g.suspendedIslandCount());
            }
        }
    }

    @Test void deterministicTwoThousandIntervalsWithFaultsAndRestart(){
        var random=new Random(1730469L);var latency=new long[2000];int faults=0;
        EmbeddedPermanentGrid g=new EmbeddedPermanentGrid(4);
        try{
            five(g);
            for(int t=0;t<2000;t++){
                if(t>0&&t%100==0){
                    var old=g;g=EmbeddedPermanentGrid.restore(old.save());old.close();
                    var fired=new AtomicBoolean();hook(network(g,1+2*random.nextInt(4)),r->{fired.set(true);r.add(0,Double.NaN);});
                    long start=System.nanoTime();g.tick(t,16);latency[t]=System.nanoTime()-start;
                    assertTrue(fired.get());faults++;
                }else{
                    long start=System.nanoTime();g.tick(t,16);latency[t]=System.nanoTime()-start;
                }
                assertFalse(g.suspended(id(9)),"control suspended at "+t);
                if(t%50==0||t==1999)assertTrue(Double.isFinite(joules(g.save(),9)));
            }
            double delivered=joules(g.save(),9);
            Arrays.sort(latency);
            System.out.println("IED_DEEP|ENDURANCE|ticks=2000|restarts=19|faults="+faults+"|controlJ="+delivered+"|p95ms="+latency[1899]/1e6+"|maxms="+latency[1999]/1e6);
            assertTrue(delivered>0);assertEquals(19,faults);
        }finally{g.close();}
    }
}
