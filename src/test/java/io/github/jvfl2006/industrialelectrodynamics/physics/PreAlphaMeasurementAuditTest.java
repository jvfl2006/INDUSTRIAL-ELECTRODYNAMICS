package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PreAlphaMeasurementAuditTest {
    @Test void frequencyWithDcOffset(){
        var m=new SignalSampler();SignalSampler.Snapshot r=null;
        for(int j=0;j<6000;j++){var s=m.add(24+4*Math.sin(2*Math.PI*60*j/2000),0,.0005);if(s!=null)r=s;}
        assertNotNull(r);assertEquals(60,r.frequency(),.02);assertEquals(24,r.reading().meanVolts(),1e-8);
    }
    @Test void variableStepFrequencyAndUniformTrace(){
        var m=new SignalSampler();SignalSampler.Snapshot r=null;double t=0;
        for(int j=0;j<4000;j++){double dt=j%2==0?.0002:.0003;t+=dt;var s=m.add(12*Math.sin(2*Math.PI*50*t),0,dt);if(s!=null)r=s;}
        assertNotNull(r);assertEquals(50,r.frequency(),.1);assertEquals(1,r.trace().length);
    }
    @Test void rejectPartialWindowAfterInvalidSample(){
        var m=new SignalSampler();for(int j=0;j<500;j++)m.add(24,1,.001);m.add(Double.NaN,1,.001);
        SignalSampler.Snapshot r=null;for(int j=0;j<1000;j++){var s=m.add(12,2,.001);if(s!=null)r=s;}
        assertNotNull(r);assertEquals(12,r.reading().meanVolts(),1e-8);assertEquals(2,r.reading().meanAmps(),1e-8);
    }
    @Test void phasorDoesNotPretendVariableStepsAreUniform(){
        var m=new ThreePhaseDiagnostics();ThreePhaseDiagnostics.Reading r=null;double t=0;
        for(int j=0;j<4000;j++){double dt=j%2==0?.0002:.0003;t+=dt;double a=2*Math.PI*50*t;
            var s=m.add(Math.sin(a)*100,Math.sin(a-2*Math.PI/3)*100,Math.sin(a+2*Math.PI/3)*100,0,0,0,0,dt);if(s!=null)r=s;}
        assertNotNull(r);assertNull(r.phasors());assertEquals("ABC",r.sequence());
    }
    @Test void dcSourceRejectsInvalidTimeStep(){assertFalse(SourceSettings.DEFAULT.adequateStep(Double.POSITIVE_INFINITY));assertEquals(24,SourceSettings.DEFAULT.emf(Double.NaN));}
}
