package io.github.jvfl2006.industrialelectrodynamics;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

/** Standalone ownership check; not a Forge-world worker integration test. */
class NonlinearMixedKernelParallelTest {
    record Result(double energy,long commits) {}
    static Result simulate(int count) throws Exception {
        var rig=new NonlinearMixedKernelBenchmark.Rig(count);
        double work=0;long commits=0;
        try{
            for(int k=0;k<512;k++){
                rig.step(k);
                for(var room:rig.rooms)work+=room.outputPower()*rig.net.getDeltaTime();
            }
            for(var room:rig.rooms)commits+=room.battery.commits;
            return new Result(work,commits);
        }finally{rig.net.cleanup();}
    }
    @Test void independentWorkspacesMatchSerialReference() throws Exception{
        int[] counts={1,2,3,4};
        var reference=new ArrayList<Result>();
        for(int count:counts)reference.add(simulate(count));
        var pool=Executors.newFixedThreadPool(4);
        try{
            var jobs=new ArrayList<Callable<Result>>();
            for(int count:counts)jobs.add(()->simulate(count));
            var actual=pool.invokeAll(jobs,30,TimeUnit.SECONDS);
            for(int i=0;i<counts.length;i++){
                var expected=reference.get(i);var result=actual.get(i).get();
                assertEquals(expected.commits(),result.commits());
                assertEquals(expected.energy(),result.energy(),Math.abs(expected.energy())*1e-8);
            }
        }finally{
            pool.shutdownNow();assertTrue(pool.awaitTermination(10,TimeUnit.SECONDS));
        }
    }
}
