package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UnrestrictedAcCollectorTest {
    @Test void oldAutomaticTripsDoNotSurviveUpgrade() {
        for (String fault : new String[]{"OVERVOLTAGE","OVERCURRENT","OVERHEAT","TIME STEP / FREQUENCY"}) {
            var root=new CompoundTag();
            var old=new CompoundTag();
            old.putBoolean("enabled",false);
            old.putString("fault",fault);
            old.putDouble("temperature",500);
            old.putDouble("voltageLimit",100000);
            old.putDouble("currentLimit",800);
            root.put("IEDGenerator",old);
            var collector=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,root);
            assertTrue(collector.apiPanel().getBoolean("enabled"),fault);
            assertEquals("",collector.apiPanel().getString("fault"));
            assertEquals(500.0,collector.apiPanel().getDouble("temperature"));
            var saved=collector.snapshot().getCompound("IEDGenerator");
            assertFalse(saved.contains("voltageLimit"));
            assertFalse(saved.contains("currentLimit"));
        }
    }
    @Test void manualStopAndDiagnosticResetStayIndependent() {
        var collector=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag());
        var settings=new CompoundTag();
        settings.putInt("poles",4);
        settings.putBoolean("enabled",false);
        collector.configurePanel(settings);
        assertFalse(collector.apiPanel().getBoolean("enabled"));
        var reset=new CompoundTag();
        reset.putBoolean("reset",true);
        collector.configurePanel(reset);
        assertFalse(collector.apiPanel().getBoolean("enabled"));
        settings.putBoolean("enabled",true);
        collector.configurePanel(settings);
        collector.configurePanel(reset);
        assertTrue(collector.apiPanel().getBoolean("enabled"));
    }
}
