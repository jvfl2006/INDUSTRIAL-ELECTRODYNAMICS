package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RectifierReferenceTest {
    private final PowerDiode diode=new PowerDiode(.8,.05,0);
    @Test void diodeIsPassiveAndContinuous() {
        var d=new PowerDiode(.8,.05,1e-8);
        assertEquals(-1e-6,d.current(-100),1e-12);
        assertEquals(4.00000001,d.current(1),1e-10);
        assertEquals(.8e-8,d.current(.8),1e-12);
        for(double v=-100;v<=100;v+=.125)assertTrue(d.watts(v)>=0);
        assertThrows(IllegalArgumentException.class,()->new PowerDiode(.8,0,0));
    }
    @Test void singlePhaseBothPolaritiesAndBlocking() {
        var a=RectifierReference.solve(diode,10,24,0);
        var b=RectifierReference.solve(diode,10,0,24);
        assertEquals((24-1.6)/10.1,a.loadAmps(),1e-9);
        assertEquals(a.dcVolts(),b.dcVolts(),1e-9);
        assertEquals(a.inputWatts(),a.loadWatts()+a.diodeWatts(),1e-8);
        assertEquals(0,RectifierReference.solve(diode,10,.5,0).loadAmps(),1e-9);
    }
    @Test void commutationAndCommonMode() {
        var a=RectifierReference.solve(diode,10,24,24,0);
        assertEquals((24-1.6)/(10+.05+.025),a.loadAmps(),1e-9);
        var b=RectifierReference.solve(diode,10,124,124,100);
        assertEquals(a.dcVolts(),b.dcVolts(),1e-8);
        assertEquals(a.inputWatts(),a.loadWatts()+a.diodeWatts(),1e-8);
        assertEquals(a.inputWatts(),b.inputWatts(),1e-8);
    }
    @Test void threePhaseSixPulseAndEnergyBalance() {
        double sum=0, min=Double.POSITIVE_INFINITY,max=0,peak=220*Math.sqrt(2);
        for(int j=0;j<360;j++){
            double x=2*Math.PI*j/360;
            var s=RectifierReference.solve(diode,100,peak*Math.sin(x),
                peak*Math.sin(x-2*Math.PI/3),peak*Math.sin(x+2*Math.PI/3));
            assertTrue(s.dcVolts()>0);
            assertEquals(s.inputWatts(),s.loadWatts()+s.diodeWatts(),1e-7);
            sum+=s.dcVolts();min=Math.min(min,s.dcVolts());max=Math.max(max,s.dcVolts());
        }
        assertTrue(sum/360>510&&sum/360<515);
        assertTrue(min>460&&max<540);
    }
}
