package io.github.jvfl2006.industrialelectrodynamics;

import java.util.concurrent.*;

/** Numerical-only coordinator worker. The job owns the existing grid
 * exclusively during the interval, not a speculative replica. The bounded
 * mailbox admits a single interval; all world settlement stays on its caller. */
final class NativeAuthorityTickWorker implements AutoCloseable {
    private final Thread coordinator=Thread.currentThread();
    private final ThreadPoolExecutor executor=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(1),task->{
                var thread=new Thread(task,"IED-authority-tick");
                thread.setDaemon(true);return thread;
            });
    void requireCoordinator(){
        if(Thread.currentThread()!=coordinator)throw new IllegalStateException("authority coordinator thread required");
    }
    CompletableFuture<Void> start(EmbeddedPermanentGrid grid,long tick,int substeps,boolean heat){
        requireCoordinator();
        var completed=new CompletableFuture<Void>();
        grid.releaseNumericalLease();
        try{
            executor.execute(()->{
                try{grid.runNumericalLease(tick,substeps,heat);completed.complete(null);}
                catch(Throwable ex){completed.completeExceptionally(ex);}
            });
        }catch(RuntimeException|LinkageError ex){grid.cancelNumericalLease();throw ex;}
        return completed;
    }
    @Override public void close(){requireCoordinator();executor.shutdown();}
}
