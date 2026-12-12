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
    static CompoundTag read(ServerLevel level,IedDeviceBlockEntity view){
        if(!NativeAuthorityRuntime.suppressed(level))throw new IllegalStateException("native panel requires authority");
        var spec=NativeAuthorityRuntime.controlTarget(level,view);
        var panel=NativeAuthorityRuntime.livePanel(level,view);
        panel.put(NativePanelStamp.KEY,stamp(level,spec).write());return panel;
    }
    static void validate(ServerLevel level,IedDeviceBlockEntity view,CompoundTag config){
        var spec=NativeAuthorityRuntime.controlTarget(level,view);
        stamp(level,spec).require(config==null?null:config.getCompound(NativePanelStamp.KEY));
    }
    static void apply(ServerLevel level,IedDeviceBlockEntity view,CompoundTag config){apply(level,view,config,null);}
    static void apply(ServerLevel level,IedDeviceBlockEntity view,CompoundTag config,net.minecraft.server.level.ServerPlayer actor){
        validate(level,view,config);
        var spec=NativeAuthorityRuntime.controlTarget(level,view);
        var type=spec.type();
        if(type.equals(UrbanDistributionBoard.TYPE)&&config.contains("linkAction",3)){
            if(actor==null)throw new IllegalArgumentException("Player required");
            UrbanDistributionBoard.linkArea(level,NativeAuthorityRuntime.durable(level),spec,config,actor);return;
        }
        if(type.startsWith("urban_transformer:")&&!config.getBoolean("reset"))throw new IllegalArgumentException("Fixed ratio distribution transformer");
        if(type.equals("source")){
            boolean ac=config.getBoolean("ac");double v=config.getDouble("volts");
            if(!NativeAuthorityRuntime.configureSource(level,view,new SourceSettings(config.getBoolean("enabled"),ac?0:v,ac?v:0,ac?config.getDouble("hz"):0,ac?config.getDouble("phase"):0,config.getDouble("resistance"),config.getDouble("trip"))))
                throw new IllegalStateException("native authority lost");
            return;
        }
        if(EmbeddedPermanentGrid.batteryType(type)){
            if(!NativeAuthorityRuntime.configureBattery(level,view,config,actor))throw new IllegalStateException("native authority lost");return;
        }
        if(type.startsWith("hvdc:")&&config.contains("replaceValve",3)){
            if(!NativeAuthorityRuntime.replaceHvdcValve(level,view,config,actor))throw new IllegalStateException("native authority lost");return;
        }
        if(EmbeddedPermanentGrid.supportsFamilyPanel(type)){
            if(!NativeAuthorityRuntime.configureFamily(level,view,config))throw new IllegalStateException("native authority lost");
            return;
        }
        if(NativeAuthorityRuntime.supportsSwitchControl(type)){
            if(!config.contains("closed",1)||!config.contains("reset",1)||!config.contains("limit",99))
                throw new IllegalArgumentException("incomplete native switch command");
            if(!NativeAuthorityRuntime.commandSwitch(level,view,config.getBoolean("closed"),config.getBoolean("reset"),config.getDouble("limit")))
                throw new IllegalStateException("native authority lost");
            return;
        }
        if(!type.contains(":")&&!type.equals("lead_charger")&&!type.equals("tesla")){
            var kind=LabKind.valueOf(type);boolean applied;
            if(kind.luminaire())throw new IllegalArgumentException("Luminaire has fixed load; use external switching");
            if(kind.resistive())applied=NativeAuthorityRuntime.configureResistor(level,view,config.getDouble("resistance"));
            else if(kind.passive())applied=NativeAuthorityRuntime.configureReactive(level,view,config.getDouble("value"),config.getDouble("resistance"));
            else throw new IllegalArgumentException("native panel control not implemented for "+type);
            if(!applied)throw new IllegalStateException("native authority lost");
            return;
        }
        throw new IllegalArgumentException("native panel control not implemented for "+type);
    }
}
