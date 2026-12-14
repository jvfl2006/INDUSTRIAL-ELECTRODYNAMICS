package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.Objects;

/**
 * Persistent, per-instrument alarm. Separate from the shared read-only signal
 * journal so two physical panels may have independent limits and acknowledgement.
 *
 * A missing, invalid or stale measurement never clears or activates an alarm.
 * This object contains no Minecraft types and can be tested deterministically.
 */
public final class IcsAlarmLatch {
    public enum Direction { HIGH, LOW }
    public enum Transition { NONE, ACTIVATED, CLEARED }

    private final Direction direction;
    private boolean enabled, active, acknowledged;
    private double threshold, hysteresis;
    private long lastSampleTick = -1;

    public IcsAlarmLatch(Direction direction) {
        this.direction = Objects.requireNonNull(direction, "direction");
    }

    public Direction direction() { return direction; }
    public boolean enabled() { return enabled; }
    public boolean active() { return active; }
    public boolean acknowledged() { return acknowledged; }
    public double threshold() { return threshold; }
    public double hysteresis() { return hysteresis; }
    public long lastSampleTick() { return lastSampleTick; }

    public void configure(boolean enabled, double threshold, double hysteresis) {
        if (!Double.isFinite(threshold) || !Double.isFinite(hysteresis)
                || hysteresis < 0 || hysteresis > 1_000_000_000)
            throw new IllegalArgumentException("ICS invalid alarm threshold or hysteresis");
        // Changing an alarm starts a new independent evaluation cycle; a user
        // should never see an old active latch represented as a new threshold.
        if (this.enabled != enabled || Double.compare(this.threshold, threshold) != 0
                || Double.compare(this.hysteresis, hysteresis) != 0) {
            active = false;
            acknowledged = false;
            lastSampleTick = -1;
        }
        this.enabled = enabled;
        this.threshold = threshold;
        this.hysteresis = hysteresis;
    }

    public Transition observe(IcsSignalBus.Reading sample, long currentTick) {
        Objects.requireNonNull(sample, "sample");
        if (!enabled || sample.quality() != IcsSignalBus.Quality.GOOD
                || sample.value().isEmpty() || currentTick < sample.tick()
                || currentTick - sample.tick() > IcsSignalBus.STALE_AFTER_TICKS
                || sample.tick() <= lastSampleTick)
            return Transition.NONE;
        double value = sample.value().getAsDouble();
        lastSampleTick = sample.tick();
        boolean next = active
                ? !(direction == Direction.HIGH ? value <= threshold - hysteresis
                                            : value >= threshold + hysteresis)
                : (direction == Direction.HIGH ? value >= threshold : value <= threshold);
        if (next == active) return Transition.NONE;
        active = next;
        acknowledged = false;
        return next ? Transition.ACTIVATED : Transition.CLEARED;
    }

    public boolean acknowledge() {
        if (!enabled || !active || acknowledged) return false;
        acknowledged = true;
        return true;
    }

    /** Exact saved-state restore, without spurious transitions on world load. */
    public void restore(boolean enabled, double threshold, double hysteresis,
                        boolean active, boolean acknowledged, long lastSampleTick) {
        configure(enabled, threshold, hysteresis);
        if (lastSampleTick < -1) throw new IllegalArgumentException("ICS alarm clock invalid");
        this.active = enabled && active;
        this.acknowledged = this.active && acknowledged;
        this.lastSampleTick = lastSampleTick;
    }
}
