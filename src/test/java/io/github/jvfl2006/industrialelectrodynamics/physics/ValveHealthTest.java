package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class ValveHealthTest {
 @Test void sameArmHeatsTogetherAndFaultPersists(){var v=new ValveHealth(12);v.step(12000,new double[]{100,0,0,0,0,0},100,.05,100,25);assertEquals(v.temperature(0),v.temperature(1));assertTrue(v.temperature(0)>v.temperature(2));v.restore(0,170,1);assertEquals(1,v.failed());}
 @Test void sizingIsLineToLine(){double v=138000,f=60,q=30e6;double c=ReactiveBankSizing.capacitance(v,f,q),l=ReactiveBankSizing.inductance(v,f,q);assertEquals(q,2*Math.PI*f*c*v*v,1e-6);assertEquals(q,v*v/(2*Math.PI*f*l),1e-6);}
}
