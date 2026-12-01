package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ElectricalReferenceTest {
    @Test void dcResistor() {
        var w = VoltageWaveform.dc(24);
        var m = new MeasurementWindow();
        m.add(w.voltageAt(0), 2, 0.05);
        var r = m.reading();
        assertEquals(24, r.rmsVolts(), 1e-10);
        assertEquals(2, r.rmsAmps(), 1e-10);
        assertEquals(48, r.activeWatts(), 1e-10);
        assertEquals(2.4, r.energyJoules(), 1e-10);
    }
    @Test void acThreeCyclesPerGameTick() {
        var w = VoltageWaveform.ac(24, 60, 0);
        var m = new MeasurementWindow();
        for (int n = 0; n < 60; n++) {
            double v = w.voltageAt(n * 0.05 / 60);
            m.add(v, v / 12, 0.05 / 60);
        }
        var r = m.reading();
        assertEquals(24, r.rmsVolts(), 1e-9);
        assertEquals(2, r.rmsAmps(), 1e-9);
        assertEquals(48, r.activeWatts(), 1e-9);
        assertEquals(0, r.meanVolts(), 1e-9);
        assertEquals(2.4, r.energyJoules(), 1e-9);
    }
    @Test void reactivePhaseShift() {
        var v = VoltageWaveform.ac(24, 60, 0);
        var i = VoltageWaveform.ac(2, 60, -Math.PI / 3);
        var m = new MeasurementWindow();
        for (int n = 0; n < 60; n++) {
            double t = n * 0.05 / 60;
            m.add(v.voltageAt(t), i.voltageAt(t), 0.05 / 60);
        }
        var r = m.reading();
        assertEquals(24, r.activeWatts(), 1e-9);
        assertEquals(48, r.apparentVA(), 1e-9);
        assertEquals(0.5, r.powerFactor(), 1e-9);
    }
    @Test void mixedSignalAndValidation() {
        assertEquals(13, new VoltageWaveform(5, 12, 60, 0).steadyStateRms(), 1e-10);
        assertThrows(IllegalArgumentException.class, () -> VoltageWaveform.ac(24, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> VoltageWaveform.dc(Double.NaN));
        assertThrows(IllegalStateException.class, () -> new MeasurementWindow().reading());
        assertThrows(IllegalArgumentException.class, () -> new MeasurementWindow().add(1, 1, 0));
    }
}
