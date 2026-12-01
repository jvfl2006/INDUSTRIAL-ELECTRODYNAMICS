package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ThreePhaseVoltageMeterTest {
    @Test void balancedWithCommonModeVoltage() {
        var m=new ThreePhaseVoltageMeter();
        ThreePhaseVoltageMeter.Reading r=null;
        for(int j=0;j<1280;j++){
            double x=2*Math.PI*60*j/1280.0,peak=220*Math.sqrt(2),offset=50*Math.sin(3*x)+17;
            r=m.add(offset+peak*Math.sin(x),offset+peak*Math.sin(x-2*Math.PI/3),offset+peak*Math.sin(x+2*Math.PI/3),1.0/1280);
        }
        assertNotNull(r);
        assertEquals(220*Math.sqrt(3),r.ab(),1e-8);
        assertEquals(r.ab(),r.bc(),1e-8);
        assertEquals(r.ab(),r.ca(),1e-8);
    }
    @Test void unbalancedAndReset() {
        var m=new ThreePhaseVoltageMeter();
        assertNull(m.add(Double.NaN,0,0,1));
        var r=m.add(100,30,-20,1);
        assertEquals(70,r.ab(),1e-9);
        assertEquals(50,r.bc(),1e-9);
        assertEquals(120,r.ca(),1e-9);
        r=m.add(0,0,0,1);
        assertEquals(0,r.ab(),1e-9);
        assertEquals(0,r.bc(),1e-9);
        assertEquals(0,r.ca(),1e-9);
    }
}
