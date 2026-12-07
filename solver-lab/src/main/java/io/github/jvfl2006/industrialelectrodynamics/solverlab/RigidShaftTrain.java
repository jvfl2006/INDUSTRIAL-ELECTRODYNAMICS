package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import java.util.*;

/**
 * Native, world-independent ideal rigid transmission graph.
 * Signed ratio = omega(output)/omega(input). All shaft inertias are reflected
 * to the reference shaft. Losses here are bearing drag torques, not an invented
 * efficiency multiplier; compliant shafts and slipping couplings are separate.
 */
public final class RigidShaftTrain {
    public record Shaft(double inertia, double dragNm, double limitRpm) {
        public Shaft {
            RotationalDynamics.requirePositive(inertia, "inertia");
            RotationalDynamics.requireFinite(dragNm, "drag");
            RotationalDynamics.requirePositive(limitRpm, "rated rpm");
            if (dragNm < 0) throw new IllegalArgumentException("negative drag");
        }
    }
    private record Edge(String next, double ratio) {}
    private final Map<String,Shaft> shafts = new LinkedHashMap<>();
    private final Map<String,List<Edge>> edges = new LinkedHashMap<>();
    public void add(String id, Shaft shaft) {
        if (id == null || id.isBlank() || shaft == null || shafts.containsKey(id))
            throw new IllegalArgumentException("invalid or duplicate shaft");
        shafts.put(id, shaft);
        edges.put(id, new ArrayList<>());
    }
    public void connect(String input, String output, double ratio) {
        if (!shafts.containsKey(input) || !shafts.containsKey(output) || input.equals(output)
            || !Double.isFinite(ratio) || Math.abs(ratio) < 1e-6 || Math.abs(ratio) > 1e6)
            throw new IllegalArgumentException("invalid transmission");
        edges.get(input).add(new Edge(output,ratio));
        edges.get(output).add(new Edge(input,1/ratio));
    }
    public Map<String,Double> ratios(String reference) {
        if (!shafts.containsKey(reference)) throw new IllegalArgumentException("unknown reference");
        Map<String,Double> factors = new LinkedHashMap<>();
        ArrayDeque<String> pending = new ArrayDeque<>();
        factors.put(reference,1.0); pending.add(reference);
        while (!pending.isEmpty()) {
            String node = pending.remove();
            for (Edge edge : edges.get(node)) {
                double value = factors.get(node)*edge.ratio();
                if (!Double.isFinite(value) || Math.abs(value) < 1e-9 || Math.abs(value)>1e9)
                    throw new IllegalStateException("unsupported aggregate transmission ratio");
                Double prior = factors.putIfAbsent(edge.next(),value);
                if (prior == null) pending.add(edge.next());
                else if (Math.abs(prior-value)>1e-9*Math.max(Math.abs(prior),Math.abs(value)))
                    throw new IllegalStateException("inconsistent rigid transmission loop");
            }
        }
        return Collections.unmodifiableMap(factors);
    }
    public record Result(double referenceOmega, double reflectedInertia, double externalWorkJ,
                         double dragLossJ, Map<String,Double> rpm, Set<String> overspeed) {}
    /** One connected component; loads are signed N m measured at their own shafts. */
    public Result step(String reference,double omega,Map<String,Double> torques,double dt) {
        RotationalDynamics.requireFinite(omega,"omega");
        RotationalDynamics.requirePositive(dt,"dt");
        var ratios=ratios(reference);
        if (!ratios.keySet().containsAll(torques.keySet()))
            throw new IllegalArgumentException("torque on another component");
        double inertia=0, torque=0, drag=0;
        for (var e:ratios.entrySet()) {
            Shaft shaft=shafts.get(e.getKey()); double r=e.getValue();
            double applied=torques.getOrDefault(e.getKey(),0.0);
            RotationalDynamics.requireFinite(applied,"shaft torque");
            inertia+=shaft.inertia()*r*r;
            torque+=applied*r;
            drag+=shaft.dragNm()*Math.abs(r);
        }
        RotationalDynamics.requirePositive(inertia,"reflected inertia");
        // Symmetric friction impulses around the external work step; cannot drive the train.
        var before=RotationalDynamics.step(omega,inertia,
            RotationalDynamics.brakeTorque(omega,inertia,drag,dt*.5),dt*.5);
        var driven=RotationalDynamics.step(before.omega(),inertia,torque,dt);
        var after=RotationalDynamics.step(driven.omega(),inertia,
            RotationalDynamics.brakeTorque(driven.omega(),inertia,drag,dt*.5),dt*.5);
        double next=after.omega();
        Map<String,Double> speeds=new LinkedHashMap<>();
        Set<String> overspeed=new LinkedHashSet<>();
        for (var e:ratios.entrySet()) {
            double rpm=RotationalDynamics.rpm(next*e.getValue());
            speeds.put(e.getKey(),rpm);
            if (Math.abs(rpm)>shafts.get(e.getKey()).limitRpm()) overspeed.add(e.getKey());
        }
        return new Result(next,inertia,driven.workJ(),Math.max(0,-before.workJ()-after.workJ()),
            Collections.unmodifiableMap(speeds),Collections.unmodifiableSet(overspeed));
    }
}
