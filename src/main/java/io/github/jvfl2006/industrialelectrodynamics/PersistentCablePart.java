package io.github.jvfl2006.industrialelectrodynamics;
public interface PersistentCablePart {
    /** Immutable existing detached state, null when unavailable. */
    io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State ied$apiThermal();
    void ied$thermalTick(boolean enabled);
    /** Exact installation identity from a previous resident hanging cable, never inferred. */
    default net.minecraft.nbt.CompoundTag ied$installation(){return null;}
}
