package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DM300MathTest {
    @Test void dcAndSignedEnergy(){
        var meter=new DM300Math();DM300Math.Reading r=null;
        for(int k=0;k<250;k++){var n=meter.add(24,-2,.001);if(n!=null)r=n;}
        assertNotNull(r);assertEquals(24,r.vdc(),1e-9);assertEquals(-2,r.idc(),1e-9);
        assertEquals(0,r.vac(),1e-5);assertEquals(-48,r.watts(),1e-8);assertEquals(-1,r.pf(),1e-9);
        assertEquals(-9.6d/3600,r.wh(),1e-9);assertTrue(Double.isNaN(r.hzV()));
    }
    @Test void trueRmsAndPhaseShift(){
        var meter=new DM300Math();DM300Math.Reading r=null;double dt=1d/12000;
        for(int k=0;k<6000;k++){double a=2*Math.PI*60*k*dt;
            var n=meter.add(220*Math.sqrt(2)*Math.sin(a),8*Math.sqrt(2)*Math.sin(a-Math.PI/3),dt);if(n!=null)r=n;}
        assertNotNull(r);assertEquals(220,r.vrms(),1e-6);assertEquals(8,r.irms(),1e-6);
        assertEquals(880,r.watts(),1e-5);assertEquals(.5,r.pf(),1e-6);assertEquals(60,r.hzV(),.01);
    }
    @Test void offsetAndHarmonicRms(){
        var meter=new DM300Math();DM300Math.Reading r=null;double dt=1d/12000;
        for(int k=0;k<9000;k++){double a=2*Math.PI*60*k*dt;var n=meter.add(10+4*Math.sin(a)+3*Math.sin(3*a),0,dt);if(n!=null)r=n;}
        assertNotNull(r);assertEquals(10,r.vdc(),1e-7);assertEquals(Math.sqrt(12.5),r.vac(),1e-7);
        assertEquals(Math.sqrt(112.5),r.vrms(),1e-7);assertTrue(Double.isNaN(r.pf()));
    }
    @Test void invalidSampleDiscardsPartialWindow(){var m=new DM300Math();for(int k=0;k<100;k++)assertNull(m.add(24,1,.001));assertNull(m.add(Double.NaN,1,.001));DM300Math.Reading r=null;for(int k=0;k<200;k++){var n=m.add(12,2,.001);if(n!=null)r=n;}assertNotNull(r);assertEquals(12,r.vdc(),1e-9);assertEquals(2,r.idc(),1e-9);}
    @Test void rejectsInvalidSamples(){var meter=new DM300Math();assertNull(meter.add(Double.NaN,1,.01));assertNull(meter.add(1,1,-1));}
}
