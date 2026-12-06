package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmbeddedGeneratorDevicesTest {
    private static CompoundTag settings(double resistance) {
        var root=new CompoundTag();var data=new CompoundTag();data.putDouble("resistance",resistance);root.put("IEDGenerator",data);return root;
    }
    @Test void windingUsesNativeRLAndSurvivesSnapshot() {
        var net=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();net.addNodes(a,b);
        var winding=new EmbeddedGeneratorDevices.Winding(settings(2));
        winding.bind(net,new IElectricNode[]{a,b});
        net.addNode(new VoltageSourceCoupling(a,b,.01f,4));
        for(int i=0;i<20;i++)net.calculate(32);
        assertTrue(net.isConverged());
        assertEquals(GeneratorExcitation.field(4/2.01),winding.solvedField(),.02);
        var saved=winding.snapshot();winding.unbind();
        var restored=new EmbeddedGeneratorDevices.Winding(saved);
        assertEquals(winding.solvedField(),restored.solvedField(),1e-9);
    }
    @Test void commutatorOnlyGeneratesWithExplicitMechanicalInput() {
        var net=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();net.addNodes(a,b);
        var comm=new EmbeddedGeneratorDevices.Commutator(settings(.5));
        comm.bind(net,new IElectricNode[]{a,b});var load=new ElectricWire(10,a,b);net.addWire(load);
        comm.mechanicalSample(120,1,2,.5);
        for(int i=0;i<10;i++)net.calculate(16);
        assertTrue(net.isConverged());assertEquals(2*120*Math.PI/30,comm.apiPanel().getDouble("emf"),1e-5);
        assertTrue(load.current()>0);assertTrue(comm.reactionTorque()<0);
        comm.clearMechanicalSample();for(int i=0;i<10;i++)net.calculate(16);
        assertEquals(0,load.current(),1e-6);
        var restored=new EmbeddedGeneratorDevices.Commutator(comm.snapshot());
        assertEquals(0,restored.getAngularVelocity());
    }
    @Test void rheostatAndCarbonPileHaveCorrectTerminalCounts() {
        assertEquals(3,EmbeddedPersistentGridDevice.terminals(EmbeddedGeneratorDevices.RHEOSTAT));
        assertEquals(4,EmbeddedPersistentGridDevice.terminals(EmbeddedGeneratorDevices.CARBON));
        var rheostat=new EmbeddedGeneratorDevices.Rheostat(settings(100));rheostat.setArm(0);
        assertEquals(1,rheostat.apiPanel().getDouble("secondOhms"),1e-9);
        var pile=new EmbeddedGeneratorDevices.CarbonPile(new CompoundTag());
        assertFalse(pile.apiPanel().getBoolean("closed"));
    }
}
