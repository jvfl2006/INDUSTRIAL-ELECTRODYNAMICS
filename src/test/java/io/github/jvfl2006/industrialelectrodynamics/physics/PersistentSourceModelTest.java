package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;

final class PersistentSourceModelTest {
    @Test void sourceContinuityAndTrip() { SourceModelSmoke.main(new String[0]); }
    @Test void nativeSourceSettingsRetainDoublePrecision(){
        var model=new PersistentSourceModel();
        double resistance=.1250000001;
        model.configure(new SourceSettings(true,24,0,0,0,resistance,100));
        var step=model.begin(.001);
        org.junit.jupiter.api.Assertions.assertEquals(resistance,step.resistance(),0);
        var restored=new PersistentSourceModel();restored.restore(model.snapshot());
        org.junit.jupiter.api.Assertions.assertEquals(resistance,restored.begin(.001).resistance(),0);
    }
}
