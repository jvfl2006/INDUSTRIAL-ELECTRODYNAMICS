package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.StartupSequencerLogic.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StartupSequencerLogicTest {
    @Test void sequentialModeLocksDownstreamUntilConfirmedAndRevokesOnDrop() {
        var configs = List.of(
            new StageConfig(true, "Refrigeração", "rbmk_grp", "water_pct", CompareOp.GEQ, 80.0, 1),
            new StageConfig(true, "Barras", "rbmk_grp", "rod_level", CompareOp.LEQ, 5.0, 0)
        );
        var runtimes = List.of(new StageRuntime(), new StageRuntime());

        Map<String, Double> metrics = new HashMap<>();
        metrics.put("water_pct", 90.0);
        metrics.put("rod_level", 0.0);
        MetricReader reader = (d, m) -> OptionalDouble.of(metrics.get(m));

        // Tick 1..19 -> Stage 1 stabilizing, Stage 2 locked
        var out1 = StartupSequencerLogic.evaluate(configs, runtimes, true, false, reader);
        assertFalse(out1.masterPermissive());
        assertEquals(StageState.STABILIZING, runtimes.get(0).state);
        assertEquals(StageState.LOCKED_PREVIOUS, runtimes.get(1).state);

        // Finish 20 ticks hold time -> Stage 1 READY_FOR_CONFIRM
        for (int i = 0; i < 20; i++) {
            StartupSequencerLogic.evaluate(configs, runtimes, true, false, reader);
        }
        assertEquals(StageState.READY_FOR_CONFIRM, runtimes.get(0).state);

        // Operator confirms Stage 1 -> Stage 2 unlocks and reaches READY_FOR_CONFIRM (hold=0)
        runtimes.get(0).state = StageState.CONFIRMED;
        var out2 = StartupSequencerLogic.evaluate(configs, runtimes, true, false, reader);
        assertEquals(StageState.READY_FOR_CONFIRM, runtimes.get(1).state);
        assertFalse(out2.masterPermissive());

        // Operator confirms Stage 2 -> masterPermissive becomes true
        runtimes.get(1).state = StageState.CONFIRMED;
        var out3 = StartupSequencerLogic.evaluate(configs, runtimes, true, true, reader);
        assertTrue(out3.masterPermissive());
        assertFalse(out3.revokedMaster());

        // Upstream water drops! Stage 1 fails, Stage 2 locks, masterReleased is revoked!
        metrics.put("water_pct", 40.0);
        var out4 = StartupSequencerLogic.evaluate(configs, runtimes, true, true, reader);
        assertFalse(out4.masterPermissive());
        assertTrue(out4.revokedMaster());
        assertEquals(StageState.CONDITION_FAILED, runtimes.get(0).state);
        assertEquals(StageState.LOCKED_PREVIOUS, runtimes.get(1).state);
    }

    @Test void autoDetectBuildsRbmkAndLeviathanChecklist() {
        var probes = List.of(
            new DeviceProbe("rbmk_core", List.of("water_pct", "meltdown_pct", "rod_level", "steam_pressure")),
            new DeviceProbe("leviathan_1", List.of("bearing_temp", "rpm"))
        );
        var stages = StartupSequencerLogic.autoDetectStages(probes, 6);
        assertEquals(5, stages.size());
        assertEquals("water_pct", stages.get(0).metric());
        assertEquals("meltdown_pct", stages.get(1).metric());
        assertEquals("rod_level", stages.get(2).metric());
        assertEquals("steam_pressure", stages.get(3).metric());
        assertEquals("bearing_temp", stages.get(4).metric());
    }
}
