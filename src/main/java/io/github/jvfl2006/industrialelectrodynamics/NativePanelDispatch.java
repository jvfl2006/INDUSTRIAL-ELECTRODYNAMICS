package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;

/** Shared server-side panel route. Player permissions/reach remain in LabNetwork.
 * Native authority never falls through to a legacy family configuration or panel.
 * Family adapters are extended here as their full controls are migrated. */
final class NativePanelDispatch {
    private NativePanelDispatch(){}
    private static NativePanelStamp stamp(ServerLevel level,EmbeddedPermanentGrid.Device spec){
        return new NativePanelStamp(level.dimension().location(),NativeAuthorityRuntime.durable(level).generation(),spec.id(),spec.position());
    }
    static CompoundTag read(ServerLevel level,IedElectricBlockEntity view){
        if(!NativeAuthorityRuntime.suppressed(level))throw new IllegalStateException("native panel requires authority");
        var spec=NativeAuthorityRuntime.controlTarget(level,view);
        var panel=NativeAuthorityRuntime.livePanel(level,view);
        panel.put(NativePanelStamp.KEY,stamp(level,spec).write());return panel;
    }
    static void validate(ServerLevel level,IedElectricBlockEntity view,CompoundTag config){
        var spec=NativeAuthorityRuntime.controlTarget(level,view);
        stamp(level,spec).require(config==null?null:config.getCompound(NativePanelStamp.KEY));
    }
    static void apply(ServerLevel level,IedElectricBlockEntity view,CompoundTag config){
        validate(level,view,config);
        var spec=NativeAuthorityRuntime.controlTarget(level,view);
        var type=spec.type();
        if(type.equals("source")&&view instanceof ProgrammableSourceEntity source){
            boolean ac=config.getBoolean("ac");double v=config.getDouble("volts");
            if(!NativeAuthorityRuntime.configureSource(level,source,new SourceSettings(config.getBoolean("enabled"),ac?0:v,ac?v:0,ac?config.getDouble("hz"):0,ac?config.getDouble("phase"):0,config.getDouble("resistance"),config.getDouble("trip"))))
                throw new IllegalStateException("native authority lost");
            return;
        }
        if(view instanceof LabDeviceEntity lab){
            var kind=LabKind.valueOf(type);boolean applied;
            if(kind.resistive())applied=NativeAuthorityRuntime.configureResistor(level,lab,config.getDouble("resistance"));
            else if(kind.passive())applied=NativeAuthorityRuntime.configureReactive(level,lab,config.getDouble("value"),config.getDouble("resistance"));
            else throw new IllegalArgumentException("native panel control not implemented for "+type);
            if(!applied)throw new IllegalStateException("native authority lost");
            return;
        }
        throw new IllegalArgumentException("native panel control not implemented for "+type);
    }
}
