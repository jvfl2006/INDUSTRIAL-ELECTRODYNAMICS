package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ResistorPhysicsTest {
 private final ResistorPhysics.Profile p=new ResistorPhysics.Profile(1,100000,10,100,250,10,180,120,300,.0004,"Nichrome");
 @Test void nominalEquilibriumAndCooling(){var s=ResistorPhysics.advance(p,ResistorPhysics.State.COLD,Math.sqrt(1000),Math.sqrt(10),10000);assertEquals(140,s.celsius(),1e-6);assertFalse(s.failed());assertEquals(1e6,s.energy(),.01);var c=ResistorPhysics.advance(p,s,0,0,10000);assertEquals(20,c.celsius(),1e-6);assertEquals(s.energy(),c.energy());}
 @Test void heatRaisesResistanceAndFailureLatches(){var s=ResistorPhysics.advance(p,ResistorPhysics.State.COLD,100,10,100);assertTrue(s.celsius()>20);assertTrue(s.failed());assertEquals(ResistorPhysics.OPEN_R,ResistorPhysics.resistance(p,10,s));var c=ResistorPhysics.advance(p,s,0,0,10000);assertTrue(c.failed());assertEquals(20,c.celsius(),1e-6);assertEquals(10.48,ResistorPhysics.resistance(p,10,new ResistorPhysics.State(140,0,0,false)),1e-9);}
 @Test void timestepIndependentConstantPower(){var a=ResistorPhysics.advance(p,ResistorPhysics.State.COLD,20,2,10);var b=ResistorPhysics.State.COLD;for(int j=0;j<1000;j++)b=ResistorPhysics.advance(p,b,20,2,.01);assertEquals(a.celsius(),b.celsius(),1e-8);assertEquals(a.energy(),b.energy(),1e-8);}
 @Test void rejectsInvalidAndOvervoltageAges(){assertFalse(p.valid(Double.NaN));assertFalse(p.valid(.5));assertTrue(p.valid(10));var s=ResistorPhysics.advance(p,ResistorPhysics.State.COLD,1000,0,10);assertTrue(s.failed());assertEquals(0,s.energy());assertEquals(20,s.celsius());}
}
