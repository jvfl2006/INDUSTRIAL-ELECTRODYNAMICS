package io.github.jvfl2006.industrialelectrodynamics.api;

/** Server-side physical cable maintenance, not player placement permission.
 * Implementations must preserve native entity/part lifecycle and graph bookkeeping.
 */
public interface PhysicalCableOperations<C> {
    void removeFailedConductor(C cable);
    void updateResistance(C cable,java.util.function.DoubleSupplier targetOhms);
}
