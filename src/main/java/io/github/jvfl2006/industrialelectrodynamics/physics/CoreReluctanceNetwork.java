package io.github.jvfl2006.industrialelectrodynamics.physics;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Reduces a game core with parallel return limbs to a single linked flux.
 * Every winding must encircle the same flux, even when the return limbs
 * divide it. A winding on a bypass needs a separate magnetic state. */
public final class CoreReluctanceNetwork {
    public record Edge(int from, int to) {}
    public record Winding(int edge, int direction) {}
    public record Geometry(double reluctanceLength, double fluxAreaLanes, List<Integer> windingSigns, List<Double> fluxShares) {}

    private CoreReluctanceNetwork() {}

    public static Optional<Geometry> reduce(int[] lanes, List<Edge> edges, List<Winding> windings) {
        int count = lanes.length;
        if (count < 3 || count > CoreMagnetics.MAX_SEGMENTS || edges.size() > 3 * count
                || windings.isEmpty() || Arrays.stream(lanes).anyMatch(lane -> lane < 1 || lane > CoreMagnetics.MAX_LANES)) {
            throw new IllegalArgumentException("invalid magnetic geometry");
        }
        var adjacent = new ArrayList<List<Integer>>(count);
        for (int i = 0; i < count; i++) adjacent.add(new ArrayList<>());
        var conductance = new double[edges.size()];
        var uniqueEdges = new java.util.HashSet<Edge>();
        for (int i = 0; i < edges.size(); i++) {
            var edge = edges.get(i);
            if (edge.from() < 0 || edge.to() >= count || edge.from() >= edge.to() || !uniqueEdges.add(edge)) {
                throw new IllegalArgumentException("invalid magnetic edge");
            }
            adjacent.get(edge.from()).add(i);
            adjacent.get(edge.to()).add(i);
            conductance[i] = 2.0 / (1.0 / lanes[edge.from()] + 1.0 / lanes[edge.to()]);
        }
        int reference = windings.get(0).edge();
        int referenceDirection = windings.get(0).direction();
        for (var winding : windings) {
            if (winding.edge() < 0 || winding.edge() >= edges.size() || Math.abs(winding.direction()) != 1) {
                throw new IllegalArgumentException("invalid winding edge");
            }
        }
        var referenceEdge = edges.get(reference);
        int source = referenceDirection == 1 ? referenceEdge.to() : referenceEdge.from();
        int sink = referenceDirection == 1 ? referenceEdge.from() : referenceEdge.to();
        // In the cut core, another winding must be an unavoidable edge on
        // every return path. Reachability proves this independently of rounding.
        if (reach(source, reference, -1, edges, adjacent) != count) return Optional.empty();
        for (var winding : windings) {
            if (winding.edge() != reference && reach(source, reference, winding.edge(), edges, adjacent, sink)) {
                return Optional.empty();
            }
        }
        var potential = potentials(count, edges, conductance, reference, source, sink);
        if (potential == null) return Optional.empty();
        var outgoing = new double[count];
        var signs = new ArrayList<Integer>(windings.size());
        for (int i = 0; i < edges.size(); i++) {
            var edge = edges.get(i);
            double flow = i == reference ? referenceDirection
                : (potential[edge.from()] - potential[edge.to()]) * conductance[i];
            if (flow > 0) outgoing[edge.from()] += flow;
            else outgoing[edge.to()] -= flow;
        }
        for (var winding : windings) {
            var edge = edges.get(winding.edge());
            int direction = winding.edge() == reference ? referenceDirection
                : potential[edge.from()] > potential[edge.to()] ? 1 : -1;
            signs.add(direction * winding.direction());
        }
        double area = Math.min(lanes[source], lanes[sink]);
        for (int i = 0; i < count; i++) {
            if (outgoing[i] > 0) area = Math.min(area, lanes[i] / outgoing[i]);
        }
        // The equivalent path includes the winding edge removed by the solve.
        double reluctanceLength = potential[source] + 1.0 / conductance[reference];
        var shares = Arrays.stream(outgoing).map(flow -> Math.max(0, Math.min(1, flow))).boxed().toList();
        return Optional.of(new Geometry(reluctanceLength, Math.max(1, area), List.copyOf(signs), shares));
    }

    private static boolean reach(int start, int reference, int omitted, List<Edge> edges,
                                 List<List<Integer>> adjacent, int target) {
        return visited(start, reference, omitted, edges, adjacent)[target];
    }

    private static int reach(int start, int reference, int omitted, List<Edge> edges, List<List<Integer>> adjacent) {
        int count = 0;
        for (boolean visited : visited(start, reference, omitted, edges, adjacent)) if (visited) count++;
        return count;
    }

    private static boolean[] visited(int start, int reference, int omitted, List<Edge> edges, List<List<Integer>> adjacent) {
        var visited = new boolean[adjacent.size()];
        var queue = new ArrayDeque<Integer>();
        visited[start] = true;
        queue.add(start);
        while (!queue.isEmpty()) {
            int current = queue.removeFirst();
            for (int id : adjacent.get(current)) {
                if (id == reference || id == omitted) continue;
                var edge = edges.get(id);
                int next = edge.from() == current ? edge.to() : edge.from();
                if (!visited[next]) {
                    visited[next] = true;
                    queue.addLast(next);
                }
            }
        }
        return visited;
    }

    // Grounded graph Laplacian. Matrix-vector products visit only real edges.
    static double[] potentials(int count, List<Edge> edges, double[] g, int cut, int source, int sink) {
        var result = new double[count];
        var residual = new double[count];
        residual[source] = 1;
        var direction = residual.clone();
        var product = new double[count];
        double error = 1;
        for (int step = 0; step < 4 * count; step++) {
            Arrays.fill(product, 0);
            for (int i = 0; i < edges.size(); i++) {
                if (i == cut) continue;
                var edge = edges.get(i);
                double flow = g[i] * (direction[edge.from()] - direction[edge.to()]);
                product[edge.from()] += flow;
                product[edge.to()] -= flow;
            }
            product[sink] = 0;
            double curvature = 0;
            for (int i = 0; i < count; i++) curvature += direction[i] * product[i];
            if (!(curvature > 0) || !Double.isFinite(curvature)) return null;
            double scale = error / curvature;
            double nextError = 0;
            for (int i = 0; i < count; i++) {
                result[i] += scale * direction[i];
                residual[i] -= scale * product[i];
                nextError += residual[i] * residual[i];
            }
            if (nextError < 1e-20) return result;
            if (!Double.isFinite(nextError)) return null;
            double correction = nextError / error;
            for (int i = 0; i < count; i++) direction[i] = residual[i] + correction * direction[i];
            error = nextError;
        }
        return null;
    }
}
