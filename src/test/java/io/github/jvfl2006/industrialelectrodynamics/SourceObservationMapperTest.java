package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SourceObservationMapperTest {
    @Test void completedReadingIsCopiedExactlyWithoutAdvancingModel() {
        var model = new PersistentSourceModel();
        model.configure(new SourceSettings(true,240,0,0,0,.01,100));
        for (int i=0;i<20;i++) assertTrue(model.finish(model.begin(.05),true,239.5,2.5));
        var before = model.snapshot();
        var reading = model.reading();
        assertNotNull(reading);
        long count = model.solvedSamples();
        var observation = SourceObservationMapper.observe(model,Residency.LOADED);
        var data = observation.snapshot().orElseThrow();
        assertEquals(Residency.LOADED,observation.residency());
        assertEquals(240,data.dcVolts());
        assertEquals(model.actualStep(),data.stepSeconds());
        assertEquals(count,data.solvedSamples());
        assertEquals(before.deliveredJ(),data.deliveredJoules());
        assertEquals(before.internalLossJ(),data.internalLossJoules());
        assertEquals(new Measurement(reading.seconds(),reading.meanVolts(),reading.meanAmps(),
            reading.rmsVolts(),reading.rmsAmps(),reading.activeWatts(),reading.apparentVA(),
            reading.energyJoules(),reading.powerFactor()),data.measurement().orElseThrow());
        assertEquals(before,model.snapshot());
        assertEquals(count,model.solvedSamples());
        assertSame(reading,model.reading());
    }
    @Test void probingDoesNotConsumePendingAcSolverStep() {
        var model = new PersistentSourceModel();
        model.configure(new SourceSettings(true,0,240,60,30,.02,100));
        var step = model.begin(.0005);
        var before = model.snapshot();
        var observation = SourceObservationMapper.observe(model,Residency.DETACHED_CONNECTED);
        var data = observation.snapshot().orElseThrow();
        assertEquals(240,data.acRmsVolts());
        assertEquals(60,data.frequencyHz());
        assertEquals(30,data.phaseDegrees());
        assertTrue(data.measurement().isEmpty());
        assertEquals(before,model.snapshot());
        assertTrue(model.finish(step,true,step.voltage(),1));
        assertEquals(1,model.solvedSamples());
        assertFalse(model.finish(step,true,step.voltage(),1));
    }
    @Test void missingMeasurementAndMissingSourceAreNotZero() {
        var model = new PersistentSourceModel();
        var pending = SourceObservationMapper.observe(model,Residency.DETACHED_PENDING);
        assertTrue(pending.snapshot().orElseThrow().measurement().isEmpty());
        assertTrue(SourceObservation.unavailable().snapshot().isEmpty());
        assertThrows(IllegalArgumentException.class,()->new SourceObservation(Residency.LOADED,Optional.empty()));
        assertThrows(IllegalArgumentException.class,()->new SourceObservation(Residency.CATALOG_ONLY,pending.snapshot()));
    }
}
