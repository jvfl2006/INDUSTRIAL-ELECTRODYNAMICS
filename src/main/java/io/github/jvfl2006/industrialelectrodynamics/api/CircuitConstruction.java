package io.github.jvfl2006.industrialelectrodynamics.api;

/** Internal construction port. Backend types are generic, not part of this package.
 * Calls are synchronous, in the existing builder's order. A null node retains
 * the backend reference-node semantics. Native construction retains double precision.
 * A different backend must explicitly document any precision narrowing.
 */
public interface CircuitConstruction<N,W,C> {
    void setTerminalCount(int count);
    N terminalNode(int index);
    N addInternalNode();
    void addWire(W wire);
    void addComponent(C component);
    void connect(double resistance,N a,N b);
    void couple(double ratio,double resistance,N p1,N p2,N s1,N s2);
}
