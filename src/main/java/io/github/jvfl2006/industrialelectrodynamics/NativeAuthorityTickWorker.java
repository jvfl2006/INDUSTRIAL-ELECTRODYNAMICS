package io.github.jvfl2006.industrialelectrodynamics;

import java.util.concurrent.*;
import java.util.function.Supplier;

/** A bounded mailbox and permanent owner of the numerical grid. The
 * coordinator submits detached commands; it never reacquires the grid. */
final class NativeAuthorityTickWorker implements AutoCloseable {
    private final Thread coordinator=Thread.currentThread();
    private final ThreadPoolExecutor executor=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(1),task->{
                var thread=new Thread(task,"IED-authority-owner");
                thread.setDaemon(true);return thread;
            });
    void requireCoordinator(){
        if(Thread.currentThread()!=coordinator)throw new IllegalStateException("authority coordinator thread required");
    }
    private <T> CompletableFuture<T> submit(Supplier<T> action){
        requireCoordinator();
        var result=new CompletableFuture<T>();
        executor.execute(()->{
            try{result.complete(action.get());}
            catch(Throwable ex){result.completeExceptionally(ex);}
        });
        return result;
    }
    <T> T call(Supplier<T> action){
        try{return submit(action).join();}
        catch(CompletionException ex){
            if(ex.getCause() instanceof RuntimeException failure)throw failure;
            if(ex.getCause() instanceof Error failure)throw failure;
            throw ex;
        }
    }
    void adopt(EmbeddedPermanentGrid grid){call(()->{grid.adoptOwner(this);return null;});}
    CompletableFuture<Void> start(EmbeddedPermanentGrid grid,long tick,int substeps,boolean heat){
        requireCoordinator();
        if(!grid.permanentlyOwned())grid.activateOwner(this);
        return submit(()->{grid.ownedTick(tick,substeps,heat);return null;});
    }
    @Override public void close(){requireCoordinator();executor.shutdown();}
}
