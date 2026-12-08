package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AcExpansionNativeTest {
    @Test void acPickupCannotExportMoreThanRotorEnergy(){
        var n=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag());m.bind(n,new IElectricNode[]{a,b});n.addWire(new ElectricWire(2,a,b));
        m.mechanicalSample(1800,1,2,.5);
        for(int j=0;j<20;j++)n.calculate(128);
        var s=m.snapshot().getCompound("IEDGenerator");double energy=.5*Math.pow(1800*Math.PI/30,2);
        assertTrue(s.getDouble("shaftJ")<=energy+1e-4);
        assertTrue(s.getDouble("outputJ")>0);
        assertEquals(s.getDouble("shaftJ"),s.getDouble("outputJ")+s.getDouble("lossJ")+s.getDouble("unresolvedJ"),1e-4);
        var restored=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,m.snapshot());assertFalse(restored.apiPanel().getBoolean("active"));m.unbind();n.cleanup();
    }
    @Test void unformedHvdcCannotEnableAndKeepsValveHistory(){
        var m=new EmbeddedHvdcConverter(HvdcRating.HV69,new CompoundTag());var t=new CompoundTag();t.putBoolean("enabled",true);t.putBoolean("acToDc",true);t.putDouble("acTarget",69000);t.putDouble("dcTarget",200000);t.putDouble("hz",60);
        assertThrows(IllegalArgumentException.class,()->m.configurePanel(t));assertFalse(m.apiPanel().getBoolean("formed"));
        var circuit=EmbeddedCircuitAccess.isolated(5);m.build(circuit);assertEquals(0,circuit.internal().size());
        var saved=m.snapshot();var list=saved.getCompound("IEDHvdc").getList("valveHistory",10);assertEquals(12,list.size());list.getCompound(0).putDouble("damage",1);
        var restored=new EmbeddedHvdcConverter(HvdcRating.HV69,saved);assertEquals(1,restored.apiPanel().getInt("failedValves"));var reset=new CompoundTag();reset.putBoolean("reset",true);assertThrows(IllegalArgumentException.class,()->restored.configurePanel(reset));
    }
    @Test void rectifierModesCannotChangeWhileRunning(){
        var m=new EmbeddedAdvancedConverter(ConverterKind.MV_RECTIFIER_3K3,new CompoundTag());var t=new CompoundTag();t.putDouble("volts",400);t.putDouble("hz",60);t.putDouble("dcTarget",1000);t.putBoolean("enabled",true);m.configurePanel(t);
        t.putBoolean("regulated",true);assertThrows(IllegalArgumentException.class,()->m.configurePanel(t));
        t.putBoolean("regulated",false);t.putBoolean("enabled",false);m.configurePanel(t);t.putBoolean("regulated",true);m.configurePanel(t);assertTrue(m.apiPanel().getBoolean("regulated"));
    }
}
