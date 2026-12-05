package io.github.jvfl2006.industrialelectrodynamics.api;

/** Live network connection operations. Internal caller owns validation,
 * world-thread scheduling and lifetime; this contract grants no placement permission.
 * Physical cable persistence/placement is not an ephemeral branch.
 */
public interface ConnectionOperations<E,N,W> {
    N prepare(E a,E b);
    void attachWire(N network,W wire);
    void detachWire(W wire);
}
