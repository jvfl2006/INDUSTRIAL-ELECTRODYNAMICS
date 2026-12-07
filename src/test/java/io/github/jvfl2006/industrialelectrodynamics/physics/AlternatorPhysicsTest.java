package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AlternatorPhysicsTest {
 @Test void frequencyAndSignedRotation(){assertEquals(60,AlternatorPhysics.hz(1800,4));assertEquals(120,AlternatorPhysics.hz(-1800,8));assertEquals(-Math.PI/2,AlternatorPhysics.advance(0,-1800,4,1.0/240),1e-9);}
 @Test void phasesAndPowerLedger(){for(int j=0;j<100;j++){double a=j*.1,k0=AlternatorPhysics.coefficient(20,3,0,a),k1=AlternatorPhysics.coefficient(20,3,1,a),k2=AlternatorPhysics.coefficient(20,3,2,a);assertEquals(0,k0+k1+k2,1e-9);var w=AlternatorPhysics.work(k0,1800,-3,.25,.001);assertEquals(w.shaftJ(),w.outputJ()+w.heatJ(),1e-10);assertTrue(w.heatJ()>=0);}}
}
