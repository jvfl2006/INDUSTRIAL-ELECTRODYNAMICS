package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Dimension-scoped, server-owned instrumentation registry. This class has no
 * dependencies on Minecraft, HBM, Forge or an electrical/thermodynamic solver.
 * Every published reading must originate from an authoritative server adapter.
 *
 * Histories are sampled values, not reconstructed values or invented readings.
 * Stale/unavailable sources never report a fake zero.
 */
public final class IcsSignalBus {
    public static final int MAX_SIGNALS = 4096;
    public static final int HISTORY_CAPACITY = 120;
    public static final int EVENT_CAPACITY = 1024;
    public static final long STALE_AFTER_TICKS = 40;

    public record Key(String dimension, long position, String metric) {
        public Key {
            Objects.requireNonNull(dimension, "dimension");
            Objects.requireNonNull(metric, "metric");
            if (dimension.length() > 128 || !dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
                throw new IllegalArgumentException("Invalid dimension identifier");
            if (!metric.matches("[a-z][a-z0-9_]{0,47}"))
                throw new IllegalArgumentException("Invalid signal identifier");
        }
    }

    public enum Quality { GOOD, STALE, INVALID, OFFLINE }
    public enum Direction { HIGH, LOW }

    public record Reading(long tick, OptionalDouble value, String unit, Quality quality) {
        public Reading {
            if (tick < 0 || value == null || quality == null || unit == null || unit.length() > 24)
                throw new IllegalArgumentException("Invalid instrumentation sample");
            if (value.isPresent() && !Double.isFinite(value.getAsDouble()))
                throw new IllegalArgumentException("Non-finite instrumentation sample");
            if (quality == Quality.GOOD && value.isEmpty())
                throw new IllegalArgumentException("Good sample must contain a value");
        }
        /** A channel sweep or binding must see an observation from this tick, not a cached good value. */
        public boolean observedAt(long now) { return tick == now && quality == Quality.GOOD && value.isPresent(); }
        Reading withQuality(Quality target) { return new Reading(tick, value, unit, target); }
    }

    public record AlarmState(Direction direction, double threshold, double hysteresis,
                             boolean active, boolean acknowledged) {}

    public record AlarmEvent(long tick, Key signal, Direction direction, boolean active,
                             OptionalDouble measuredValue, boolean acknowledged) {}

    private static final class Alarm {
        final Direction direction;
        final double threshold, hysteresis;
        boolean active, acknowledged;
        Alarm(Direction direction, double threshold, double hysteresis) {
            this.direction = direction;
            this.threshold = threshold;
            this.hysteresis = hysteresis;
        }
        boolean shouldActivate(double v) {
            return direction == Direction.HIGH ? v >= threshold : v <= threshold;
        }
        boolean shouldClear(double v) {
            return direction == Direction.HIGH ? v <= threshold - hysteresis : v >= threshold + hysteresis;
        }
        AlarmState snapshot() {
            return new AlarmState(direction, threshold, hysteresis, active, acknowledged);
        }
    }

    private static final class Stream {
        final ArrayDeque<Reading> history = new ArrayDeque<>();
        final EnumMap<Direction, Alarm> alarms = new EnumMap<>(Direction.class);
        Reading latest;
        void append(Reading reading) {
            if (history.size() == HISTORY_CAPACITY) history.removeFirst();
            history.addLast(reading);
            latest = reading;
        }
    }

    // LRU bounds memory when players create and destroy instruments for hours.
    private final LinkedHashMap<Key, Stream> streams = new LinkedHashMap<>(64, .75f, true);
    private final ArrayDeque<AlarmEvent> events = new ArrayDeque<>();
    private long evictions, discardedEvents;

    public synchronized int size() { return streams.size(); }
    public synchronized long evictions() { return evictions; }
    public synchronized long discardedEvents() { return discardedEvents; }

    private Stream stream(Key key) {
        Objects.requireNonNull(key, "signal");
        Stream result = streams.get(key);
        if (result != null) return result;
        if (streams.size() >= MAX_SIGNALS) {
            Key eldest = streams.keySet().iterator().next();
            streams.remove(eldest);
            evictions++;
        }
        result = new Stream();
        streams.put(key, result);
        return result;
    }

    /**
     * Accept one observation from an authoritative adapter. Out-of-order and
     * duplicate ticks cannot overwrite newer samples or trigger repeated alarms.
     */
    public synchronized boolean publish(Key key, long tick, double value, String unit) {
        if (tick < 0 || unit == null || unit.length() > 24)
            throw new IllegalArgumentException("Invalid timestamp or unit");
        Stream stream = stream(key);
        if (stream.latest != null && tick <= stream.latest.tick()) return false;
        boolean finite = Double.isFinite(value);
        Reading reading = new Reading(tick,
                finite ? OptionalDouble.of(value) : OptionalDouble.empty(),
                unit, finite ? Quality.GOOD : Quality.INVALID);
        stream.append(reading);
        if (finite) {
            for (Alarm alarm : stream.alarms.values()) {
                boolean next = alarm.active ? !alarm.shouldClear(value) : alarm.shouldActivate(value);
                if (next != alarm.active) {
                    alarm.active = next;
                    alarm.acknowledged = false;
                    pushEvent(new AlarmEvent(tick, key, alarm.direction, next, OptionalDouble.of(value), false));
                }
            }
        }
        return true;
    }

    private void pushEvent(AlarmEvent event) {
        if (events.size() == EVENT_CAPACITY) {
            events.removeFirst();
            discardedEvents++;
        }
        events.addLast(event);
    }

    /** Unknown sources are OFFLINE. Loaded-but-no-longer-updated sources become STALE. */
    public synchronized Reading current(Key key, long now) {
        if (now < 0) throw new IllegalArgumentException("negative tick");
        Stream stream = streams.get(key);
        if (stream == null || stream.latest == null)
            return new Reading(now, OptionalDouble.empty(), "", Quality.OFFLINE);
        Reading sample = stream.latest;
        if (now < sample.tick() || now - sample.tick() > STALE_AFTER_TICKS)
            return sample.withQuality(Quality.STALE);
        return sample;
    }

    public synchronized List<Reading> history(Key key, int limit) {
        if (limit < 0 || limit > HISTORY_CAPACITY)
            throw new IllegalArgumentException("History bound");
        Stream stream = streams.get(key);
        if (stream == null || limit == 0) return List.of();
        ArrayList<Reading> copy = new ArrayList<>(stream.history);
        return List.copyOf(copy.subList(Math.max(0, copy.size() - limit), copy.size()));
    }

    public synchronized List<Key> signalsAt(String dimension, long position) {
        ArrayList<Key> result = new ArrayList<>();
        for (Key key : streams.keySet())
            if (key.dimension().equals(dimension) && key.position() == position) result.add(key);
        result.sort((a, b) -> a.metric().compareTo(b.metric()));
        return List.copyOf(result);
    }

    public synchronized void configureAlarm(Key key, Direction direction,
                                             double threshold, double hysteresis) {
        Objects.requireNonNull(direction, "direction");
        if (!Double.isFinite(threshold) || !Double.isFinite(hysteresis)
                || hysteresis < 0 || hysteresis > 1_000_000_000)
            throw new IllegalArgumentException("Invalid alarm threshold/hysteresis");
        Stream stream = stream(key);
        Alarm old = stream.alarms.get(direction);
        if (old != null && old.active)
            pushEvent(new AlarmEvent(stream.latest == null ? 0 : stream.latest.tick(),
                    key, direction, false, OptionalDouble.empty(), old.acknowledged));
        stream.alarms.put(direction, new Alarm(direction, threshold, hysteresis));
        if (stream.latest != null && stream.latest.quality() == Quality.GOOD)
            updateConfiguredAlarm(key, stream, stream.alarms.get(direction));
    }

    private void updateConfiguredAlarm(Key key, Stream stream, Alarm alarm) {
        double value = stream.latest.value().getAsDouble();
        if (alarm.shouldActivate(value)) {
            alarm.active = true;
            alarm.acknowledged = false;
            pushEvent(new AlarmEvent(stream.latest.tick(), key, alarm.direction, true, OptionalDouble.of(value), false));
        }
    }

    public synchronized void clearAlarm(Key key, Direction direction) {
        Stream stream = streams.get(key);
        if (stream != null) stream.alarms.remove(direction);
    }

    public synchronized boolean acknowledge(Key key, Direction direction) {
        Stream stream = streams.get(key);
        if (stream == null) return false;
        Alarm alarm = stream.alarms.get(direction);
        if (alarm == null || !alarm.active) return false;
        alarm.acknowledged = true;
        return true;
    }

    public synchronized Optional<AlarmState> alarm(Key key, Direction direction) {
        Stream stream = streams.get(key);
        Alarm a = stream == null ? null : stream.alarms.get(direction);
        return a == null ? Optional.empty() : Optional.of(a.snapshot());
    }

    public synchronized List<AlarmEvent> recentEvents(int limit) {
        if (limit < 0 || limit > EVENT_CAPACITY)
            throw new IllegalArgumentException("Event bound");
        ArrayList<AlarmEvent> copy = new ArrayList<>(events);
        return List.copyOf(copy.subList(Math.max(0, copy.size() - limit), copy.size()));
    }

    public synchronized void reset() {
        streams.clear();
        events.clear();
    }
}
