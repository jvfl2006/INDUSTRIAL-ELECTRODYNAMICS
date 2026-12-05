package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.*;
import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Location;

/** Read-only projection of the already-existing native graph. Implemented by its existing mixin. */
public interface GridGraphReadView {
    GraphObservation ied$apiGraph();
    TerminalObservation ied$apiTerminal(TerminalRef terminal);
    CableList ied$apiCables(Location location);
}
