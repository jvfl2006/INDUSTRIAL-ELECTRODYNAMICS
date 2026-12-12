package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.MeasurementWindow;
import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentResistorModel;
public final class PanelData {
    public static void putReading(CompoundTag t, MeasurementWindow.Reading m){
        if(m==null)return;
        t.putBoolean("measured",true);
        t.putDouble("vrms",m.rmsVolts()); t.putDouble("irms",m.rmsAmps());
        t.putDouble("vdc",m.meanVolts()); t.putDouble("idc",m.meanAmps());
        t.putDouble("watts",m.activeWatts()); t.putDouble("va",m.apparentVA());
        t.putDouble("pf",m.powerFactor()); t.putDouble("joules",m.energyJoules());
    }
    static CompoundTag source(PersistentSourceModel model) {
        synchronized(model){
        var snapshot = model.snapshot();
        var s = snapshot.settings(); boolean tripped = snapshot.tripped();
        CompoundTag t = new CompoundTag();
        t.putString("kind", "source");
        t.putBoolean("enabled", s.enabled() && !tripped);
        t.putBoolean("ac", s.hz() > 0);
        t.putDouble("volts", s.hz() > 0 ? s.rms() : s.dc());
        t.putDouble("hz", s.hz() > 0 ? s.hz() : 60);
        t.putDouble("phase", s.phaseDegrees());
        t.putDouble("resistance", s.resistance());
        t.putDouble("trip", s.tripAmps());
        t.putString("state", model.state());
        t.putDouble("dt", model.actualStep());
        t.putDouble("deliveredJ",snapshot.deliveredJ()); t.putDouble("internalLossJ",snapshot.internalLossJ());
        PanelData.putReading(t, model.reading());
        return t;
        }
    }

    static CompoundTag resistor(LabKind k,PersistentResistorModel model){
        synchronized(model){
            var snap=model.snapshot();var p=k.resistor;var state=snap.heat();var m=model.reading();
            var t=new CompoundTag();t.putString("kind",k.id);t.putDouble("value",0);t.putDouble("resistance",snap.baseOhms());t.putDouble("stored",0);
            t.putBoolean("resistor",true);t.putBoolean("failed",state.failed());t.putString("material",p.material());
            t.putDouble("minR",p.minOhms());t.putDouble("maxR",p.maxOhms());t.putDouble("ratedP",p.watts());t.putDouble("ratedV",p.volts());t.putDouble("ratedI",p.amps());
            t.putDouble("actualR",io.github.jvfl2006.industrialelectrodynamics.physics.ResistorPhysics.resistance(p,snap.baseOhms(),state));
            t.putDouble("temperature",state.celsius());t.putDouble("failureC",p.failureC());
            t.putDouble("thermalJ",io.github.jvfl2006.industrialelectrodynamics.physics.ResistorPhysics.thermalEnergy(p,state));t.putDouble("energy",state.energy());t.putDouble("damage",state.damage());
            t.putString("state",state.failed()?"FAILED":state.celsius()>=525?"GLOWING":state.celsius()>20+p.nominalRise()?"OVERHEAT":m==null?"IDLE":"ON");
            if(m!=null){putReading(t,m.reading());t.putDouble("dt",m.dt());t.putDouble("frequency",m.frequency());t.putDouble("instantV",m.instantaneousV());t.putDouble("instantI",m.instantaneousI());}
            if(k.luminaire()){
                t.putBoolean("luminaire",true);t.putInt("kelvin",UrbanLighting.kelvin(k));t.putInt("maximumLight",UrbanLighting.maximum(k));
                int light=UrbanLighting.light(t.getDouble("watts"),p.watts(),UrbanLighting.maximum(k),t.getBoolean("measured")&&!state.failed());
                t.putInt("light",light);t.putString("state",state.failed()?"FAILED":light>0?"ON":"IDLE");
            }
            return t;
        }
    }
}
