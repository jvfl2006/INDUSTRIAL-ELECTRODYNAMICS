package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.MeasurementWindow;
public final class PanelData {
    public static void putReading(CompoundTag t, MeasurementWindow.Reading m){
        if(m==null)return;
        t.putBoolean("measured",true);
        t.putDouble("vrms",m.rmsVolts()); t.putDouble("irms",m.rmsAmps());
        t.putDouble("vdc",m.meanVolts()); t.putDouble("idc",m.meanAmps());
        t.putDouble("watts",m.activeWatts()); t.putDouble("va",m.apparentVA());
        t.putDouble("pf",m.powerFactor()); t.putDouble("joules",m.energyJoules());
    }
}
