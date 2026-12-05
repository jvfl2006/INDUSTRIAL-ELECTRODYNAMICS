package io.github.jvfl2006.industrialelectrodynamics.api;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

/** Transient observations of existing game-side publications, never new simulation steps. */
public interface RuntimeReadAccess extends DeviceReadAccess {
    record InstrumentReading(long gameTick,int slot,String mode,String status,boolean valid,
                             OptionalDouble value,Map<String,Double> metrics) {
        public InstrumentReading {
            Objects.requireNonNull(mode);Objects.requireNonNull(status);Objects.requireNonNull(value);
            metrics=Map.copyOf(metrics);
            if(valid!=value.isPresent()||value.isPresent()&&!Double.isFinite(value.getAsDouble())||
                metrics.values().stream().anyMatch(v->!Double.isFinite(v)))throw new IllegalArgumentException("instrument reading");
        }
    }
    enum EventKind { ARC_EMISSION, CORONA_EMISSION, CONTACT_EXPOSURE, ARC_EXPOSURE, NATIVE_DAMAGE_FEEDBACK }
    /** Energy budgets and absorbed energy are distinct events; never sum them as a total. Native feedback has no joule estimate. */
    record ElectricalEvent(long gameTick,EventKind kind,double x,double y,double z,
                           Optional<UUID> entity,OptionalDouble joules,OptionalDouble bodyJoules,
                           OptionalDouble gameDamage,boolean rf) {
        public ElectricalEvent {
            Objects.requireNonNull(kind);Objects.requireNonNull(entity);Objects.requireNonNull(joules);
            Objects.requireNonNull(bodyJoules);Objects.requireNonNull(gameDamage);
        }
    }
    record EventLog(boolean enabled,long discarded,List<ElectricalEvent> events) {
        public EventLog {events=List.copyOf(events);}
    }
    Optional<InstrumentReading> instrument(UUID player);
    EventLog events();
}
