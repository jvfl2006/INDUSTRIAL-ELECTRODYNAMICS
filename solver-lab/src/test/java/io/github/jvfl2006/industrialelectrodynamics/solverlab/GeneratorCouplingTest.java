package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GeneratorCouplingTest {
    private static final class FixedSpeedRotor implements IRotor {
        float rpm = 300;
        float tickTorque;
        public float getInertia() { return 0; } // ideal speed-controlled test fixture
        public float getAngularVelocity() { return rpm; }
        public void applyTickForce(float force) { tickTorque += force; }
    }

    @Test void excitationRotationAndElectricalReaction() {
        var net = new ElectricalNetwork(true);
        var positive = new FloatingNode();
        var negative = new FloatingNode();
        net.addNodes(positive, negative);
        var rotor = new FixedSpeedRotor();
        var generator = new GeneratorCoupling(positive, negative, .5f, rotor);
        float[] field = {2f};
        generator.setFieldStrengthProvider(() -> field[0]);
        var load = new ElectricWire(10, positive, negative);
        net.addNode(generator);
        net.addWire(load);
        for (int t = 0; t < 10; t++) net.calculate(4);
        assertTrue(net.isConverged());
        double emf = 2 * rotor.getAngularVelocityRadians();
        assertEquals(emf, generator.getVoltage(), 1e-5);
        assertEquals(emf / 10.5, load.current(), 1e-5);
        rotor.tickTorque = 0;
        net.calculate(4);
        assertEquals(-2 * load.current(), rotor.tickTorque, 1e-4);
        rotor.rpm = -300;
        for (int t = 0; t < 10; t++) net.calculate(4);
        assertEquals(-emf / 10.5, load.current(), 1e-5);
        field[0] = 0;
        for (int t = 0; t < 10; t++) net.calculate(4);
        assertEquals(0, load.current(), 1e-5);
    }
}
