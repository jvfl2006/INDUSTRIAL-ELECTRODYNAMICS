package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal;
/** Implemented only by the native wire entity mixin; transfers thermal state, not ownership. */
public interface CableThermalView {
    RemoteCableThermal.State ied$captureThermal();
    void ied$restoreThermal(RemoteCableThermal.State state);
}
