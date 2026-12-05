package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;

/** Original IEDSource NBT schema; the view does not need the electrical
 * implementation in order to restore its seed or write a projection. */
final class SourceStateCodec {
    private SourceStateCodec(){}
    static PersistentSourceModel.Snapshot read(CompoundTag cfg){
        var settings=new SourceSettings(cfg.getBoolean("Enabled"),cfg.getDouble("DC"),cfg.getDouble("RMS"),
            cfg.getDouble("Hz"),cfg.getDouble("Phase"),cfg.getDouble("Resistance"),cfg.getDouble("TripAmps"));
        boolean tripped=cfg.getBoolean("Tripped");
        if(cfg.contains("ModelSchema")){
            if(cfg.getInt("ModelSchema")!=1||!cfg.contains("Angle",6)||!cfg.contains("DeliveredJ",6)||!cfg.contains("InternalLossJ",6))
                throw new IllegalArgumentException("invalid source model schema");
            return new PersistentSourceModel.Snapshot(settings,tripped,cfg.getDouble("Angle"),cfg.getDouble("DeliveredJ"),cfg.getDouble("InternalLossJ"));
        }
        return new PersistentSourceModel.Snapshot(settings,tripped,Math.toRadians(settings.phaseDegrees()),0,0);
    }
    static CompoundTag write(PersistentSourceModel.Snapshot snapshot,boolean earthReference,double quality){
        var s=snapshot.settings();var cfg=new CompoundTag();
        cfg.putBoolean("EarthReference",earthReference);cfg.putDouble("EarthQuality",quality);
        cfg.putBoolean("Enabled",s.enabled());cfg.putBoolean("Tripped",snapshot.tripped());
        cfg.putInt("ModelSchema",1);cfg.putDouble("Angle",snapshot.angle());
        cfg.putDouble("DeliveredJ",snapshot.deliveredJ());cfg.putDouble("InternalLossJ",snapshot.internalLossJ());
        cfg.putDouble("DC",s.dc());cfg.putDouble("RMS",s.rms());cfg.putDouble("Hz",s.hz());
        cfg.putDouble("Phase",s.phaseDegrees());cfg.putDouble("Resistance",s.resistance());cfg.putDouble("TripAmps",s.tripAmps());
        return cfg;
    }
}
