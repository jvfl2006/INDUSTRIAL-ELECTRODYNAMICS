package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Collection;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;

/** Server-thread-only transitional bridge. Returns a copied collection of native
 * part references for immediate extraction, never stored by the embedded solver. */
public interface EmbeddedWorldGraphView {
    Collection<TransmissionLinePart> ied$worldBridgeParts();
}
