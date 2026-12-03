package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PreAlphaEnergyAuditTest {
    @Test void unresolvedExportNeverCreditsInput(){
        assertEquals(50,ConverterEnergy.afterUnresolvedExport(100,45,.9),1e-9);
        assertEquals(0,ConverterEnergy.afterUnresolvedExport(10,45,.9),1e-9);
        assertEquals(100,ConverterEnergy.afterUnresolvedExport(100,0,.9),1e-9);
        assertThrows(IllegalArgumentException.class,()->ConverterEnergy.afterUnresolvedExport(100,Double.NaN,.9));
    }
    @Test void thermalRelayCoolsWithoutASolvedCircuit(){
        var m=new ProtectionLogic.Monitor(ProtectionLogic.Mode.THERMAL,2);
        m.restore(new double[]{2,2},ProtectionLogic.Cause.OVERLOAD);
        assertFalse(m.reset());m.idle(16);
        assertEquals(2*Math.exp(-2),m.heat(),1e-10);
        assertEquals(ProtectionLogic.Cause.OVERLOAD,m.cause());
        assertTrue(m.reset());
    }
    @Test void badMeasurementDoesNotCompleteAnInterruptedRcdWindow(){
        var m=new ProtectionLogic.Monitor(ProtectionLogic.Mode.DIFFERENTIAL,2);
        var c=new ProtectionLogic.Settings(100,.03,220,.04,15,false);
        m.sample(c,new double[]{220,0},new double[]{1,0},.03,true);
        m.sample(c,new double[]{Double.NaN,0},new double[]{1,0},.01,true);
        assertEquals(ProtectionLogic.Cause.NONE,m.sample(c,new double[]{220,0},new double[]{1,0},.01,true));
    }
}
