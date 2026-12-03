package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DM300ProbeMathTest {
    @Test void resistanceUsesMeasuredTestSignal(){
        assertEquals(100,DM300ProbeMath.resistance(.1,.001),1e-9);
        assertEquals(60e6,DM300ProbeMath.resistance(2.0,2.0/60e6),1e-3);
        assertTrue(Double.isNaN(DM300ProbeMath.resistance(1,0)));
    }
    @Test void complexImpedanceAndReactiveValues(){
        double f=10,c=.001,l=.1;
        var z=DM300ProbeMath.impedance(.1,-.001/(2*Math.PI*f*c),.001,0);
        assertEquals(100,z.resistance(),1e-9);
        assertEquals(c,DM300ProbeMath.capacitance(z.reactance(),f),1e-10);
        var y=DM300ProbeMath.impedance(.01,.001*2*Math.PI*f*l,.001,0);
        assertEquals(l,DM300ProbeMath.inductance(y.reactance(),f),1e-10);
        assertTrue(Double.isNaN(DM300ProbeMath.inductance(z.reactance(),f)));
        assertTrue(Double.isNaN(DM300ProbeMath.capacitance(y.reactance(),f)));
    }
}
