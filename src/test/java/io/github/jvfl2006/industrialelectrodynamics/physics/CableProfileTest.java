package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CableProfileTest {
 @Test void insulated70Reference(){var p=CableProfile.IED_COPPER_70_INSULATED;assertTrue(p.insulated);assertEquals(70,p.areaMm2);assertEquals(CableProfile.IED_COPPER_70.resistance(1,20),p.resistance(1,20),1e-12);assertFalse(CableInsulationState.failedAfterHeating(p,false,20));assertTrue(CableInsulationState.failedAfterHeating(p,false,p.insulationTemperature));}
 @Test void copperReference(){var p=CableProfile.IED_COPPER_2_5;assertEquals(.06896,p.resistance(10,20),1e-8);}
 @Test void lengthAreaMaterial(){var p=CableProfile.IED_COPPER_70;assertEquals(2*p.resistance(1,20),p.resistance(2,20),1e-12);assertEquals(28*p.resistance(1,20),CableProfile.IED_COPPER_2_5.resistance(1,20),1e-12);assertEquals(2.82e-8/(240e-6),CableProfile.IED_ALUMINIUM_240.resistance(1,20),1e-12);}
 @Test void thermal(){var p=CableProfile.IED_COPPER_16_INSULATED;assertEquals(1+.00393*60,p.resistance(1,80)/p.resistance(1,20),1e-10);assertEquals(55.1936,p.thermalCapacity(1),1e-6);assertEquals(4*p.loss(10,20,10),p.loss(10,20,20),1e-9);}
 @Test void geometry(){var p=CableProfile.IED_COPPER_70;assertEquals(10*Math.sqrt(1.02),p.sagLength(10,0,1.02,1.15),1e-10);assertEquals(10,p.sagLength(0,-10,1.02,1.15),1e-10);}
 @Test void rejectInvalid(){var p=CableProfile.IED_COPPER_70;assertThrows(IllegalArgumentException.class,()->p.resistance(0,20));assertThrows(IllegalArgumentException.class,()->p.resistance(1,Double.NaN));}
}
