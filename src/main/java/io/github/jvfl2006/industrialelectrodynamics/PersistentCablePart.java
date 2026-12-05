package io.github.jvfl2006.industrialelectrodynamics;
public interface PersistentCablePart {
    /** Immutable existing detached state, null when unavailable. */
    io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State ied$apiThermal();
    void ied$thermalTick(boolean enabled);
}
