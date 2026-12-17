package io.github.jvfl2006.industrialelectrodynamics;

import org.junit.jupiter.api.Test;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class NativeSimulationWorkerTest {
    static final class State implements AutoCloseable {
        final Thread owner = Thread.currentThread();
        final AtomicReference<Thread> closed;
        int value;
        State(AtomicReference<Thread> closed) { this.closed = closed; }
        int increment() {
            assertSame(owner, Thread.currentThread());
            return ++value;
        }
        public void close() {
            assertSame(owner, Thread.currentThread());
            closed.set(Thread.currentThread());
        }
    }

    @Test void ownershipAndFifo() throws Exception {
        var closed = new AtomicReference<Thread>();
        var worker = new NativeSimulationWorker<>("test-owner", 8, () -> new State(closed));
        try {
            var owner = worker.submit(s -> s.owner).get(5, TimeUnit.SECONDS);
            assertNotSame(Thread.currentThread(), owner);
            var a = worker.submit(State::increment);
            var b = worker.submit(State::increment);
            assertEquals(1, a.get(5, TimeUnit.SECONDS).intValue());
            assertEquals(2, b.get(5, TimeUnit.SECONDS).intValue());
            worker.closeAsync().get(5, TimeUnit.SECONDS);
            assertSame(owner, closed.get());
            assertThrows(ExecutionException.class, () -> worker.submit(State::increment).get(5, TimeUnit.SECONDS));
        } finally { worker.closeAsync().get(5, TimeUnit.SECONDS); }
    }

    @Test void boundedQueueReservesShutdownSlot() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var worker = new NativeSimulationWorker<>("test-bounded", 2, () -> new State(new AtomicReference<>()));
        try {
            var running = worker.submit(s -> {
                entered.countDown();
                try { if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError("timeout"); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new AssertionError(e); }
                return s.increment();
            });
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            var queued = worker.submit(State::increment);
            var rejected = worker.submit(State::increment);
            assertInstanceOf(RejectedExecutionException.class,
                    assertThrows(ExecutionException.class, () -> rejected.get(5, TimeUnit.SECONDS)).getCause());
            var stopped = worker.closeAsync();
            release.countDown();
            assertEquals(1, running.get(5, TimeUnit.SECONDS).intValue());
            assertEquals(2, queued.get(5, TimeUnit.SECONDS).intValue());
            stopped.get(5, TimeUnit.SECONDS);
        } finally { release.countDown(); worker.closeAsync().get(5, TimeUnit.SECONDS); }
    }

    @Test void operationFailurePropagates() throws Exception {
        var worker = new NativeSimulationWorker<>("test-failure", 8, () -> new State(new AtomicReference<>()));
        try {
            var failed = worker.submit(s -> { throw new IllegalArgumentException("test"); });
            assertInstanceOf(IllegalArgumentException.class,
                    assertThrows(ExecutionException.class, () -> failed.get(5, TimeUnit.SECONDS)).getCause());
            assertEquals(1, worker.submit(State::increment).get(5, TimeUnit.SECONDS).intValue());
        } finally { worker.closeAsync().get(5, TimeUnit.SECONDS); }
    }

    @Test void initializationFailurePropagates() throws Exception {
        var worker = new NativeSimulationWorker<State>("test-init-failure", 8,
                () -> { throw new IllegalStateException("factory failed"); });
        try {
            assertThrows(ExecutionException.class, () -> worker.submit(State::increment).get(5, TimeUnit.SECONDS));
        } finally { worker.closeAsync().get(5, TimeUnit.SECONDS); }
    }
}
