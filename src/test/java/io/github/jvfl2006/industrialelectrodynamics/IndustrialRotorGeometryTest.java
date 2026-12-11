package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialRotorGeometry;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class IndustrialRotorGeometryTest {
    @Test void metricRotorMassAndInertiaScaleWithActualDimensions(){
        double small=IndustrialRotorGeometry.inertiaKgM2(1),large=IndustrialRotorGeometry.inertiaKgM2(3);
        assertEquals(9,IndustrialRotorGeometry.massKg(3)/IndustrialRotorGeometry.massKg(1),1e-10);
        assertEquals(81,large/small,1e-10);
        assertTrue(small>470&&small<480);assertTrue(large>38000&&large<39000);
        assertEquals(large,IndustrialRotorGeometry.segmentInertia(true),.01);
    }
    @Test void metricInertiaBuffersInrushWithoutCreatingPower(){
        double j=IndustrialRotorGeometry.inertiaKgM2(3)*8,omega=RotationalDynamics.radiansPerSecond(1680),netTorque=1671.33-8000;
        var transientStep=RotationalDynamics.step(omega,j,netTorque,.5);
        assertTrue(RotationalDynamics.rpm(transientStep.omega())>1679);
        assertEquals(.5*j*(transientStep.omega()*transientStep.omega()-omega*omega),transientStep.workJ(),1e-5);
        assertTrue(RotationalDynamics.step(omega,j,netTorque,100).omega()<omega);
        assertEquals(0,RotationalDynamics.driveTorque(omega,omega,j,1671.33,.05),0);
    }
}
