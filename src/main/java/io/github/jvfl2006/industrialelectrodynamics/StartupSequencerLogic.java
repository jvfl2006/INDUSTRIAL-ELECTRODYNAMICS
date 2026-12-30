package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;

/** Pure state machine and auto-detection logic for the modular Startup Sequencer & Permissive Interlock system. */
public final class StartupSequencerLogic {
    private StartupSequencerLogic() {}

    public static final int MAX_STAGES = 12;

    public enum StageState {
        LOCKED_PREVIOUS,
        CONDITION_FAILED,
        STABILIZING,
        READY_FOR_CONFIRM,
        CONFIRMED
    }

    public enum CompareOp {
        GEQ(">="),
        LEQ("<="),
        EQ("=="),
        NEQ("!=");

        private final String symbol;
        CompareOp(String symbol) { this.symbol = symbol; }
        public String symbol() { return symbol; }

        public boolean matches(double actual, double target) {
            if (!Double.isFinite(actual) || !Double.isFinite(target)) return false;
            return switch (this) {
                case GEQ -> actual >= target;
                case LEQ -> actual <= target;
                case EQ -> Math.abs(actual - target) <= 0.05;
                case NEQ -> Math.abs(actual - target) > 0.05;
            };
        }

        public CompareOp next() {
            var vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    public record StageConfig(
        boolean enabled,
        String label,
        String device,
        String metric,
        CompareOp op,
        double target,
        int holdSeconds
    ) {
        public static final StageConfig EMPTY = new StageConfig(false, "Stage", "", "", CompareOp.GEQ, 80.0, 3);

        public StageConfig normalized() {
            return new StageConfig(
                enabled,
                label == null || label.isBlank() ? "Stage" : label.trim(),
                device == null ? "" : device.trim(),
                metric == null ? "" : metric.trim(),
                op == null ? CompareOp.GEQ : op,
                Double.isFinite(target) ? target : 0.0,
                Math.max(0, Math.min(60, holdSeconds))
            );
        }
    }

    public static final class StageRuntime {
        public StageState state = StageState.CONDITION_FAILED;
        public int holdTicks;
        public double lastValue;
        public boolean hasValue;
    }

    public record StepOutcome(boolean masterPermissive, boolean revokedMaster, String blockingReason) {}

    public interface MetricReader {
        OptionalDouble read(String device, String metric);
    }

    /** Evaluates all stages in order, updating hold timers, handling upstream drops, and computing master permissive. */
    public static StepOutcome evaluate(
        List<StageConfig> configs,
        List<StageRuntime> runtimes,
        boolean sequentialMode,
        boolean currentlyMasterReleased,
        MetricReader reader
    ) {
        return evaluate(configs, runtimes, sequentialMode, currentlyMasterReleased, false, false, true, reader);
    }

    public static StepOutcome evaluate(
        List<StageConfig> configs,
        List<StageRuntime> runtimes,
        boolean sequentialMode,
        boolean currentlyMasterReleased,
        boolean hotRestartMode,
        boolean lotoLockout,
        boolean selfTestDone,
        MetricReader reader
    ) {
        int count = Math.min(configs.size(), runtimes.size());
        boolean allPreviousConfirmed = true;
        int enabledCount = 0;
        String firstBlocker = "";

        if (lotoLockout) {
            firstBlocker = "LOTO ATIVO (Em manutenção)";
        } else if (!selfTestDone) {
            firstBlocker = "SELF-TEST pendente (aperte LAMP TEST)";
        }

        for (int i = 0; i < count; i++) {
            StageConfig cfg = configs.get(i).normalized();
            StageRuntime rt = runtimes.get(i);
            if (!cfg.enabled()) {
                rt.state = StageState.LOCKED_PREVIOUS;
                rt.holdTicks = 0;
                rt.hasValue = false;
                continue;
            }
            enabledCount++;

            if (lotoLockout || !selfTestDone) {
                rt.state = StageState.LOCKED_PREVIOUS;
                rt.holdTicks = 0;
                allPreviousConfirmed = false;
                continue;
            }

            if (sequentialMode && !allPreviousConfirmed) {
                rt.state = StageState.LOCKED_PREVIOUS;
                rt.holdTicks = 0;
                if (firstBlocker.isEmpty()) firstBlocker = cfg.label() + " (aguardando etapa anterior)";
                continue;
            }

            OptionalDouble reading = (cfg.device().isEmpty() || cfg.metric().isEmpty())
                ? OptionalDouble.empty()
                : reader.read(cfg.device(), cfg.metric());

            if (reading.isEmpty()) {
                rt.hasValue = false;
                rt.holdTicks = 0;
                rt.state = StageState.CONDITION_FAILED;
                allPreviousConfirmed = false;
                if (firstBlocker.isEmpty()) firstBlocker = cfg.label() + " (sem telemetria)";
                continue;
            }

            double val = reading.getAsDouble();
            rt.lastValue = val;
            rt.hasValue = true;

            double effectiveTarget = cfg.target();
            if (hotRestartMode && cfg.op() == CompareOp.LEQ && cfg.label().toLowerCase(Locale.ROOT).contains("térmica")) {
                effectiveTarget = Math.max(effectiveTarget, cfg.metric().contains("pct") ? 75.0 : 600.0);
            }

            if (!cfg.op().matches(val, effectiveTarget)) {
                rt.holdTicks = 0;
                rt.state = StageState.CONDITION_FAILED;
                allPreviousConfirmed = false;
                if (firstBlocker.isEmpty()) {
                    firstBlocker = String.format(Locale.ROOT, "%s (%.1f %s %.1f)", cfg.label(), val, cfg.op().symbol(), effectiveTarget);
                }
                continue;
            }

            int holdSec = hotRestartMode ? cfg.holdSeconds() * 2 : cfg.holdSeconds();
            int requiredTicks = Math.max(0, holdSec) * 20;
            if (rt.state == StageState.CONFIRMED) {
                rt.holdTicks = requiredTicks;
            } else if (rt.holdTicks < requiredTicks) {
                rt.holdTicks++;
                rt.state = StageState.STABILIZING;
                allPreviousConfirmed = false;
                if (firstBlocker.isEmpty()) {
                    firstBlocker = String.format(Locale.ROOT, "%s (estabilizando %ds/%ds)", cfg.label(), rt.holdTicks / 20, holdSec);
                }
            } else {
                rt.state = StageState.READY_FOR_CONFIRM;
                allPreviousConfirmed = false;
                if (firstBlocker.isEmpty()) firstBlocker = cfg.label() + " (aguardando CONFIRM)";
            }
        }

        boolean allEnabledConfirmed = !lotoLockout && selfTestDone && enabledCount > 0 && allPreviousConfirmed;
        boolean permissive = currentlyMasterReleased ? (!lotoLockout && selfTestDone && enabledCount > 0) : allEnabledConfirmed;
        boolean revoked = currentlyMasterReleased && !permissive;
        if (permissive && !currentlyMasterReleased && firstBlocker.isEmpty()) {
            firstBlocker = "Aguardando chave MASTER RELEASE";
        } else if (enabledCount == 0 && firstBlocker.isEmpty()) {
            firstBlocker = "Nenhuma etapa configurada";
        }
        return new StepOutcome(permissive, revoked, firstBlocker);
    }

    public record DeviceProbe(String deviceName, List<String> metrics) {}

    /** Automatically builds a realistic RBMK + Leviathan startup checklist from discovered devices and metrics. */
    public static List<StageConfig> autoDetectStages(List<DeviceProbe> probes, int maxSlots) {
        int slots = Math.max(1, Math.min(MAX_STAGES, maxSlots));
        var out = new ArrayList<StageConfig>();

        // Priority 1: Cooling / Water
        findFirst(probes, List.of("water_pct", "water", "coolant", "feedwater", "tank_pct"))
            .ifPresent(m -> out.add(new StageConfig(true, "Refrigeração", m.device(), m.metric(), CompareOp.GEQ, m.metric().contains("pct") ? 80.0 : 50.0, 3)));

        // Priority 2: Thermal Integrity (safe cold/warm base before pulling rods)
        findFirst(probes, List.of("meltdown_pct", "heat_pct", "core_temp", "heat", "temperature", "hull_temp"))
            .ifPresent(m -> out.add(new StageConfig(true, "Integridade Térmica", m.device(), m.metric(), CompareOp.LEQ, m.metric().contains("pct") ? 45.0 : 350.0, 3)));

        // Priority 3: Control Rods Inserted (safety check before startup)
        findFirst(probes, List.of("rod_level", "level", "control_level", "insertion"))
            .ifPresent(m -> out.add(new StageConfig(true, "Barras Inseridas", m.device(), m.metric(), CompareOp.LEQ, 5.0, 2)));

        // Priority 4: Steam / Boiler Readiness
        findFirst(probes, List.of("steam", "steam_pressure", "steam_pct", "steam_flow"))
            .ifPresent(m -> out.add(new StageConfig(true, "Prontidão de Vapor", m.device(), m.metric(), CompareOp.GEQ, 1.0, 3)));

        // Priority 5: Turbine Leviathan Permissive
        findFirst(probes, List.of("bearing_temp", "vacuum", "lube_pressure", "rpm"))
            .ifPresent(m -> {
                boolean isTemp = m.metric().contains("temp");
                out.add(new StageConfig(true, "Permissivo Turbina", m.device(), m.metric(),
                    isTemp ? CompareOp.LEQ : CompareOp.GEQ, isTemp ? 120.0 : 0.0, 3));
            });

        // Fill remaining up to available probes if we found fewer than 3
        if (out.isEmpty() && !probes.isEmpty()) {
            for (var p : probes) {
                if (out.size() >= slots) break;
                if (!p.metrics().isEmpty()) {
                    out.add(new StageConfig(true, "Check " + p.deviceName(), p.deviceName(), p.metrics().get(0), CompareOp.GEQ, 0.0, 2));
                }
            }
        }

        while (out.size() > slots) out.remove(out.size() - 1);
        return List.copyOf(out);
    }

    private record MatchedMetric(String device, String metric) {}

    private static Optional<MatchedMetric> findFirst(List<DeviceProbe> probes, List<String> candidates) {
        for (String cand : candidates) {
            for (var p : probes) {
                for (String m : p.metrics()) {
                    if (m.equalsIgnoreCase(cand) || m.toLowerCase(Locale.ROOT).endsWith("_" + cand)) {
                        return Optional.of(new MatchedMetric(p.deviceName(), m));
                    }
                }
            }
        }
        return Optional.empty();
    }
}
