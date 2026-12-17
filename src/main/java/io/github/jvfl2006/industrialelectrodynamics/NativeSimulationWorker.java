package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Stage-one ownership primitive. State is constructed, accessed and closed
 * exclusively on the worker. Callers must submit detached inputs and return
 * detached outputs; never capture world objects or leak the owned state.
 * Not yet connected to NativeAuthorityRuntime.
 */
final class NativeSimulationWorker<S extends AutoCloseable> implements AutoCloseable {
    private final ThreadPoolExecutor executor;
    private final CompletableFuture<S> initialized = new CompletableFuture<>();
    private final CompletableFuture<Void> terminated = new CompletableFuture<>();
    private boolean closing;

    NativeSimulationWorker(String name, int capacity, Supplier<S> factory) {
        Objects.requireNonNull(factory);
        if (capacity < 2) throw new IllegalArgumentException("capacity must be >= 2");
        executor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(capacity), task -> {
                    Thread t = new Thread(task, name);
                    t.setDaemon(true);
                    return t;
                });
        executor.execute(() -> {
            try { initialized.complete(Objects.requireNonNull(factory.get())); }
            catch (Throwable ex) { initialized.completeExceptionally(ex); }
        });
    }

    synchronized <R> CompletableFuture<R> submit(Function<S, R> operation) {
        Objects.requireNonNull(operation);
        if (closing) return CompletableFuture.failedFuture(new RejectedExecutionException("worker closing"));
        // Reserve one queue slot for orderly owner-thread disposal.
        if (executor.getQueue().remainingCapacity() <= 1)
            return CompletableFuture.failedFuture(new RejectedExecutionException("simulation backlog"));
        CompletableFuture<R> result = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try { result.complete(operation.apply(initialized.join())); }
                catch (Throwable ex) { result.completeExceptionally(ex); }
            });
        } catch (RejectedExecutionException ex) { result.completeExceptionally(ex); }
        return result;
    }

    synchronized CompletableFuture<Void> closeAsync() {
        if (closing) return terminated;
        closing = true;
        executor.execute(() -> {
            try {
                if (!initialized.isCompletedExceptionally()) initialized.join().close();
                terminated.complete(null);
            } catch (Throwable ex) { terminated.completeExceptionally(ex); }
        });
        executor.shutdown();
        return terminated;
    }

    /** Nonblocking: callers can observe closeAsync() for completion. */
    @Override public void close() { closeAsync(); }
}
