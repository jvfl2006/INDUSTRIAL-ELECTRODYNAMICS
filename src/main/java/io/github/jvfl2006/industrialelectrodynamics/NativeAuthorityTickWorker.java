package io.github.jvfl2006.industrialelectrodynamics;

import java.util.concurrent.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** A bounded mailbox and permanent owner of the numerical grid. The
 * coordinator submits detached commands; it never reacquires the grid. */
final class NativeAuthorityTickWorker implements AutoCloseable {
    private final Thread coordinator=Thread.currentThread();
    private volatile long solveNanos,finalizeNanos;
    long intervalNanos(){return solveNanos+finalizeNanos;}
    // Coordinator-only staging: sampled inputs carry detached values, not world
    // references. A barrier or the next interval consumes them in FIFO order.
    private final ArrayList<Runnable> staged=new ArrayList<>();
    void stage(Runnable input){requireCoordinator();staged.add(input);}
    private List<Runnable> drainStaged(){
        requireCoordinator();var batch=List.copyOf(staged);staged.clear();return batch;
    }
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
        try{var batch=drainStaged();return submit(()->{batch.forEach(Runnable::run);return action.get();}).get(5,TimeUnit.SECONDS);}
        catch(InterruptedException ex){Thread.currentThread().interrupt();throw new CompletionException(ex);}
        catch(TimeoutException ex){throw new CompletionException("IED synchronous owner deadline exceeded",ex);}
        catch(ExecutionException ex){
            if(ex.getCause() instanceof RuntimeException failure)throw failure;
            if(ex.getCause() instanceof Error failure)throw failure;
            throw ex;
        }
    }
    void adopt(EmbeddedPermanentGrid grid){call(()->{grid.adoptOwner(this);return null;});}
    CompletableFuture<EmbeddedPermanentGrid.WorldSolveFrame> start(EmbeddedPermanentGrid grid,long tick,int substeps,boolean heat,java.util.Map<java.util.UUID,EmbeddedPermanentGrid.ForgeWindow> windows){
        requireCoordinator();
        if(!grid.permanentlyOwned())grid.activateOwner(this);
        var batch=drainStaged();
        return submit(()->{long began=System.nanoTime();try{batch.forEach(Runnable::run);grid.openForgeWindows(windows);grid.ownedTick(tick,substeps,heat);return grid.captureWorldSolve();}finally{solveNanos=System.nanoTime()-began;}});
    }
    record MutationResult(EmbeddedPermanentGrid.CheckpointFrame checkpoint,RuntimeException rejection){}
    CompletableFuture<MutationResult> mutate(EmbeddedPermanentGrid grid,java.util.function.Consumer<EmbeddedPermanentGrid> command){
        requireCoordinator();
        if(!grid.permanentlyOwned())grid.activateOwner(this);
        var batch=drainStaged();
        return submit(()->{
            batch.forEach(Runnable::run);
            RuntimeException rejection=null;
            try{command.accept(grid);}
            catch(IllegalArgumentException|java.util.NoSuchElementException ex){rejection=ex;}
            // The owner captures a detached post-command state; never publish it
            // until the server thread accepts the corresponding transaction.
            return new MutationResult(grid.captureDeferredCheckpoint(),rejection);
        });
    }
    record Finalized(EmbeddedPermanentGrid.CheckpointFrame checkpoint,java.util.Map<java.util.UUID,Double> rf,java.util.List<java.util.UUID> retired){}
    CompletableFuture<Finalized> finalizeInterval(EmbeddedPermanentGrid grid,
            java.util.Map<java.util.UUID,EmbeddedPermanentGrid.ForgeWindow> windows,
            java.util.Map<java.util.UUID,Boolean> rf,java.util.List<java.util.UUID> retired){
        var batch=drainStaged();
        return submit(()->{
            long began=System.nanoTime();try{
            batch.forEach(Runnable::run);
            grid.closeForgeWindows(windows);
            var energy=grid.settleTeslaRF(rf);
            if(!retired.isEmpty())grid.editTopology(List.of(),retired,List.of(),List.of());
            return new Finalized(grid.captureDeferredCheckpoint(),energy,List.copyOf(retired));
            }finally{finalizeNanos=System.nanoTime()-began;}
        });
    }
    // The retired owner cannot publish to its replacement. Schedule cleanup
    // on the original owner after any in-flight command; never join it here.
    void abandon(Runnable cleanup){
        requireCoordinator();staged.clear();
        try{executor.execute(()->{try{cleanup.run();}catch(RuntimeException|LinkageError ex){
            com.mojang.logging.LogUtils.getLogger().warn("IED retired owner cleanup failed",ex);
        }});}catch(RejectedExecutionException ex){com.mojang.logging.LogUtils.getLogger().warn("IED retired owner cleanup deferred",ex);}
        finally{executor.shutdown();}
    }
    @Override public void close(){requireCoordinator();executor.shutdown();}
}
