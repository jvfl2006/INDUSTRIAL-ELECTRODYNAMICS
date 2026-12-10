package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CoreReluctanceNetworkTest {
    private static final List<CoreReluctanceNetwork.Edge> PARALLEL_CORE = List.of(
        edge(0, 1), edge(0, 2), edge(1, 3), edge(2, 4), edge(2, 5), edge(3, 4), edge(3, 5)
    );

    @Test void includesTheCutWindingEdgeInTheEquivalentPath() {
        var result = CoreReluctanceNetwork.reduce(new int[]{1, 1, 1},
            List.of(edge(0, 1), edge(0, 2), edge(1, 2)), List.of(winding(0, 1), winding(1, 1))).orElseThrow();
        assertEquals(3, result.reluctanceLength(), 1e-10);
        assertEquals(1, result.fluxAreaLanes(), 1e-10);
        assertEquals(List.of(1, -1), result.windingSigns());
    }

    @Test void splitsFluxAcrossParallelReturnLimbsInsteadOfAddingTheirLengths() {
        var result = CoreReluctanceNetwork.reduce(new int[]{2, 2, 2, 2, 1, 1}, PARALLEL_CORE,
            List.of(winding(0, 1), winding(1, 1), winding(2, -1))).orElseThrow();
        assertEquals(2.25, result.reluctanceLength(), 1e-10);
        assertEquals(2, result.fluxAreaLanes(), 1e-10);
        assertEquals(List.of(1, -1, -1), result.windingSigns());
        assertEquals(1, result.fluxShares().get(0), 1e-10);
        assertEquals(.5, result.fluxShares().get(4), 1e-10);
        assertEquals(.5, result.fluxShares().get(5), 1e-10);
        var branched = CoreMagnetics.forEquivalentPath(100, result.reluctanceLength(), result.fluxAreaLanes());
        var single = CoreMagnetics.forCore(100, 6);
        assertTrue(branched.inductance() > single.inductance());
        assertEquals(2 * single.knee(), branched.knee(), 1e-10);
    }

    @Test void rejectsAWindingOnJustOneLimbAndAnOpenReturnPath() {
        assertTrue(CoreReluctanceNetwork.reduce(new int[]{1, 1, 1, 1, 1, 1}, PARALLEL_CORE,
            List.of(winding(0, 1), winding(3, 1))).isEmpty());
        assertTrue(CoreReluctanceNetwork.reduce(new int[]{1, 1, 1},
            List.of(edge(0, 1), edge(1, 2)), List.of(winding(0, 1))).isEmpty());
    }

    @Test void rejectsDuplicatedMagneticEdges(){
        assertThrows(IllegalArgumentException.class,()->CoreReluctanceNetwork.reduce(
            new int[]{1,1,1},List.of(edge(0,1),edge(0,1),edge(0,2),edge(1,2)),
            List.of(winding(0,1))));
    }

    private static CoreReluctanceNetwork.Edge edge(int from, int to) {
        return new CoreReluctanceNetwork.Edge(from, to);
    }

    private static CoreReluctanceNetwork.Winding winding(int edge, int sign) {
        return new CoreReluctanceNetwork.Winding(edge, sign);
    }
}
