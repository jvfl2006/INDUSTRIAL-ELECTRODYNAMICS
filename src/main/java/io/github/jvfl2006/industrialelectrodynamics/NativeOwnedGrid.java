package io.github.jvfl2006.industrialelectrodynamics;

import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;

/**
 * Detached grid ownership boundary. The caller retains no live grid reference.
 * This is an opt-in migration primitive, not the active world authority.
 */
final class NativeOwnedGrid implements AutoCloseable {
    private final NativeSimulationWorker<EmbeddedGridSavedData> worker;
    private long lastSubmitted = Long.MIN_VALUE;

    NativeOwnedGrid(CompoundTag checkpoint, int capacity) {
        final CompoundTag input = checkpoint.copy();
        worker = new NativeSimulationWorker<>("IED-grid-owner", capacity, () -> {
            var data = EmbeddedGridSavedData.load(input);
            if (data.quarantined()) {
                String error = data.error();
                data.close();
                throw new IllegalArgumentException(error);
            }
            return data;
        });
    }

    CompletableFuture<CompoundTag> checkpoint() {
        return worker.submit(data -> data.save(new CompoundTag()).copy());
    }

    /**
     * One outstanding interval at a time. No world callback executes here.
     * A failed interval poisons this session; restore the last accepted
     * checkpoint in a new session rather than continuing partial histories.
     */
    private CompletableFuture<CompoundTag> pending;
    private boolean failed;
    synchronized CompletableFuture<CompoundTag> advance(long tick, int substeps, boolean heat) {
        if (failed || (pending != null && (!pending.isDone() || pending.isCompletedExceptionally())))
            return CompletableFuture.failedFuture(new IllegalStateException("previous interval pending or failed"));
        if (tick <= lastSubmitted || substeps < 1)
            return CompletableFuture.failedFuture(new IllegalArgumentException("invalid interval"));
        lastSubmitted = tick;
        pending = worker.submit(data -> {
            var grid = data.grid();
            grid.tick(tick, substeps, heat);
            if (!grid.activeIslandsConvergedLastTick())
                throw new IllegalStateException("native island did not converge");
            return data.save(new CompoundTag()).copy();
        });
        pending.whenComplete((value, error) -> {
            if (error != null) synchronized (this) { failed = true; }
        });
        return pending.copy();
    }

    CompletableFuture<Void> closeAsync() { return worker.closeAsync(); }
    @Override public void close() { worker.close(); }
}
