package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WindingCalibrationTest {
    @Test void legacyElectricalParametersArePreserved(){
        var state=new CompoundTag();var gen=new CompoundTag();gen.putDouble("resistance",7.5);gen.putDouble("current",20);state.put("IEDGenerator",gen);
        var model=new EmbeddedGeneratorDevices.Winding(state);var saved=model.snapshot().getCompound("IEDGenerator");
        assertEquals(7.5,saved.getDouble("resistance"));assertEquals(.075,saved.getDouble("inductance"),1e-12);
        assertEquals(20,saved.getDouble("current"));
        assertEquals(7.5,saved.getDouble("effectiveResistance"));
        assertTrue(Math.abs(model.solvedField())<=12.501);
        assertEquals(model.solvedField(),new EmbeddedGeneratorDevices.Winding(model.snapshot()).solvedField());
    }
    @Test void virtualFieldSaturatesAndThermalStateIsBounded(){
        assertEquals(.001,WindingCalibration.field(0,120),1e-12);
        assertTrue(WindingCalibration.field(2,120)>WindingCalibration.field(1,120));
        assertTrue(WindingCalibration.field(1e6,120)<=12.501);
        assertTrue(WindingCalibration.field(-1e6,120)>=-12.501);
        assertTrue(WindingCalibration.nextTemperature(20,1000,.05,100)>20);
        assertTrue(WindingCalibration.hotResistance(7.5,80)>7.5);
    }
}
