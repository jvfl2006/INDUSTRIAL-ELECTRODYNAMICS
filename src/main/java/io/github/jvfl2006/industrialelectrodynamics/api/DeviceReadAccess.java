package io.github.jvfl2006.industrialelectrodynamics.api;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/** Experimental internal API. No engine, game, mutable tag or world reference crosses this boundary. */
public interface DeviceReadAccess extends ElectricalReadAccess {
    enum Origin { LIVE_MODEL, CHECKPOINT, NONE }
    /** Scalars copied from the existing model. Keys describe quantities and SI units.
     * Missing keys mean unavailable, not zero. CHECKPOINT is saved state, never live telemetry.
     * "closed" and "requested" are different; a saved request is not a contact measurement.
     */
    record DeviceObservation(String kind, Residency residency, Origin origin, int terminalCount,
                             Map<String,Double> numbers, Map<String,Boolean> flags, Map<String,String> text) {
        public DeviceObservation {
            Objects.requireNonNull(kind); Objects.requireNonNull(residency); Objects.requireNonNull(origin);
            if (terminalCount < 0) throw new IllegalArgumentException("terminal count");
            numbers=Map.copyOf(numbers); flags=Map.copyOf(flags); text=Map.copyOf(text);
            if (numbers.values().stream().anyMatch(v->!Double.isFinite(v))) throw new IllegalArgumentException("non-finite metric");
            if (origin==Origin.NONE && (!numbers.isEmpty()||!flags.isEmpty()||!text.isEmpty()))
                throw new IllegalArgumentException("missing observation contains values");
        }
        public static DeviceObservation unavailable() {
            return new DeviceObservation("unknown",Residency.UNAVAILABLE,Origin.NONE,0,Map.of(),Map.of(),Map.of());
        }
    }
    record TerminalRef(Location location,int index) {
        public TerminalRef {
            Objects.requireNonNull(location);
            if(index<0)throw new IllegalArgumentException("terminal index");
        }
    }
    /** Graph membership is not evidence of voltage or conductivity. */
    enum TerminalState { NO_GRAPH, ABSENT, UNBOUND, BOUND }
    record TerminalObservation(TerminalRef terminal,TerminalState state,OptionalDouble instantaneousVolts) {
        public TerminalObservation {
            Objects.requireNonNull(terminal);Objects.requireNonNull(state);Objects.requireNonNull(instantaneousVolts);
            if(state!=TerminalState.BOUND&&instantaneousVolts.isPresent())throw new IllegalArgumentException("unbound voltage");
        }
    }
    record CableObservation(Optional<TerminalRef> a,Optional<TerminalRef> b,
                            boolean ownerLoaded,boolean resolved,boolean converged,
                            OptionalDouble resistanceOhms,OptionalDouble instantaneousAmps,
                            OptionalDouble instantaneousDropVolts,OptionalDouble temperatureC,
                            OptionalDouble lengthMetres,Optional<String> profile,
                            Optional<Boolean> insulationFailed,Optional<Boolean> conductorFailed) {
        public CableObservation {
            Objects.requireNonNull(a);Objects.requireNonNull(b);Objects.requireNonNull(resistanceOhms);
            Objects.requireNonNull(instantaneousAmps);Objects.requireNonNull(instantaneousDropVolts);
            Objects.requireNonNull(temperatureC);Objects.requireNonNull(lengthMetres);Objects.requireNonNull(profile);
            Objects.requireNonNull(insulationFailed);Objects.requireNonNull(conductorFailed);
            if((!resolved||!converged)&&(instantaneousAmps.isPresent()||instantaneousDropVolts.isPresent()))
                throw new IllegalArgumentException("unsolved cable sample");
        }
    }
    record CableList(boolean graphAvailable,int matchingParts,List<CableObservation> parts) {
        public CableList {
            parts=List.copyOf(parts);
            if(matchingParts<parts.size()||(!graphAvailable&&matchingParts!=0))throw new IllegalArgumentException("part count");
        }
        public boolean truncated(){return matchingParts>parts.size();}
    }
    record GraphObservation(boolean available,int parts,int resolvedParts,int loadedParts,int externalNodes,int boundNodes) {}
    /** Diagnostic metadata for a suspended virtual island, not live telemetry.
     * Missing values are unavailable; old saves may lack persisted diagnostic details.
     * A representative is a device identity, not a persistent island ID.
     */
    record NumericalDiagnostic(java.util.UUID representative,String reason,long gameTick,
                               int plannedSubsteps,int attemptedSubsteps,int iterations,
                               OptionalDouble residual,List<String> equipment,String recovery) {
        public NumericalDiagnostic {
            Objects.requireNonNull(representative);Objects.requireNonNull(reason);Objects.requireNonNull(residual);
            Objects.requireNonNull(recovery);equipment=List.copyOf(equipment);
            if(residual.isPresent()&&!Double.isFinite(residual.getAsDouble()))throw new IllegalArgumentException("nonfinite diagnostic residual");
        }
    }
    default Optional<NumericalDiagnostic> numericalDiagnostic(Location location){return Optional.empty();}
    DeviceObservation device(Location location);
    TerminalObservation terminal(TerminalRef terminal);
    /** At most 64 physical saved transmission parts touching this block. */
    CableList cables(Location location);
    GraphObservation graph();
}
