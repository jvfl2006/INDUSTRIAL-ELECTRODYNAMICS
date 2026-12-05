package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialCableRuntime;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.network.syncher.EntityDataAccessor;
import io.github.jvfl2006.industrialelectrodynamics.CableThermalView;
import io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.patryk3211.powergrid.electricity.wire.registry.WireItemEntry;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** IED cable physics through the existing entity lifecycle and contact adapter. */
@Mixin(value=BaseWireEntity.class,remap=false)
public abstract class IndustrialCableMixin implements CableThermalView {
    @Shadow @Final protected static EntityDataAccessor<Float> TEMPERATURE;
    @Shadow @Final protected static EntityDataAccessor<Byte> OVERHEAT_TICKS;
    @Shadow private boolean overheated;
    @Inject(method={"tick","m_8119_"},at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$exclusiveTick(CallbackInfo ci){
        if(io.github.jvfl2006.industrialelectrodynamics.NativeAuthorityRuntime.suppressed(((BaseWireEntity)(Object)this).level()))ci.cancel();
    }
    @Shadow private float thermalMass;
    @Shadow private float dissipationFactor;
    @Shadow protected float overheatTemperature;
    // Only the new IED entity uses the native loaded thermal step. Legacy
    // entities remain on their original tick path for old-world compatibility.
    @Inject(method="temperatureUpdate",at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$nativeThermalStep(CallbackInfo ci){
        var cable=(BaseWireEntity)(Object)this;
        if(!(cable instanceof io.github.jvfl2006.industrialelectrodynamics.IedHangingCableEntity))return;
        ci.cancel();
        if(!org.patryk3211.powergrid.collections.ModdedConfigs.server().electricity.wireOverheating.get())return;
        int ticks=cable.getEntityData().get(OVERHEAT_TICKS);
        overheated=ticks>=ThermalBehaviour.OVERHEAT_TICKS;
        if(cable.level().isClientSide||cable.getWireEntry()==null)return;
        var next=io.github.jvfl2006.industrialelectrodynamics.physics.LoadedCableThermal.step(
            cable.getTemperature(),ticks,ThermalBehaviour.OVERHEAT_TICKS,cable.current(),cable.getResistance(),
            dissipationFactor,ThermalBehaviour.getAmbientTemperature(cable.level(),cable.blockPosition()),thermalMass,overheatTemperature);
        overheated=next.overheated();
        cable.getEntityData().set(OVERHEAT_TICKS,(byte)next.overheatTicks());
        cable.getEntityData().set(TEMPERATURE,next.temperature());
    }
    @Override public RemoteCableThermal.State ied$captureThermal(){
        var cable=(BaseWireEntity)(Object)this;var p=IndustrialCableRuntime.captureProfile(cable);
        if(p==null||thermalMass<=0||!Float.isFinite(thermalMass)||!Float.isFinite(dissipationFactor)||dissipationFactor<0)return null;
        int limit=ThermalBehaviour.OVERHEAT_TICKS;
        int ticks=Math.max(0,Math.min(limit,cable.getEntityData().get(OVERHEAT_TICKS)));
        return new RemoteCableThermal.State(p,IndustrialCableRuntime.length(cable,p),cable.getTemperature(),thermalMass,dissipationFactor,
            ThermalBehaviour.STANDARD_TEMPERATURE,overheatTemperature,ticks,limit,IndustrialCableRuntime.failed(cable),cable.getPersistentData().getBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED)||ticks>=limit,p.legacy()?Math.max(1,cable.getWireCount()):0);
    }
    @Override public void ied$restoreThermal(RemoteCableThermal.State state){
        var cable=(BaseWireEntity)(Object)this;
        cable.getEntityData().set(TEMPERATURE,(float)state.temperature());
        cable.getEntityData().set(OVERHEAT_TICKS,(byte)state.overheatTicks());
        if(state.insulationFailed())cable.getPersistentData().putBoolean(IndustrialCableRuntime.FAILED,true);
        if(state.conductorFailed())cable.getPersistentData().putBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED,true);
    }
    @Unique private WireItemEntry ied$originalVisual;
    @Unique private WireItemEntry ied$failedVisual;
    @Unique private static final ResourceLocation IED_EXPOSED_COPPER=new ResourceLocation("powergrid","textures/special/copper_wire.png");

    // The same NBT is used by PG for world persistence and tracking-client packets.
    // Keep the Forge persistent flag as well, for old worlds with already burned cables.
    @Inject(method={"addAdditionalSaveData","m_7380_"},at=@At("RETURN"),remap=false)
    private void ied$writeInsulation(CompoundTag tag,CallbackInfo ci){
        var cable=(BaseWireEntity)(Object)this;
        if(IndustrialCableRuntime.profile(cable)!=null)
            tag.putBoolean(IndustrialCableRuntime.FAILED,IndustrialCableRuntime.failed(cable));
        if(cable.getPersistentData().getBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED))tag.putBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED,true);
    }
    @Inject(method={"readAdditionalSaveData","m_7378_"},at=@At("RETURN"),remap=false)
    private void ied$readInsulation(CompoundTag tag,CallbackInfo ci){
        var cable=(BaseWireEntity)(Object)this;
        if(IndustrialCableRuntime.profile(cable)!=null&&tag.getBoolean(IndustrialCableRuntime.FAILED))
            cable.getPersistentData().putBoolean(IndustrialCableRuntime.FAILED,true);
        if(tag.getBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED))cable.getPersistentData().putBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED,true);
    }
    // Presentation-only replacement: no item swap, no new graph edge, no changed thermal mass.
    // PG's hanging and routed renderers both obtain their texture from getWireEntry().
    @Inject(method="getWireEntry",at=@At("RETURN"),cancellable=true,remap=false)
    private void ied$burnedAppearance(CallbackInfoReturnable<WireItemEntry> cir){
        var cable=(BaseWireEntity)(Object)this;
        var profile=IndustrialCableRuntime.profile(cable);
        var original=cir.getReturnValue();
        if(!cable.level().isClientSide||original==null||profile==null||!profile.insulated||!IndustrialCableRuntime.failed(cable))return;
        if(ied$originalVisual!=original){
            ied$originalVisual=original;
            ied$failedVisual=new WireItemEntry(original.resistancePerItem(),original.itemsPerMeter(),original.maximumLength(),
                original.thermalMass(),original.maximumCurrent(),IED_EXPOSED_COPPER,original.horizontalCoefficient(),
                original.verticalCoefficient(),original.wireThickness(),false,original.cord(),false);
        }
        cir.setReturnValue(ied$failedVisual);
    }
    @Inject(method="getColor",at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$burnedColor(CallbackInfoReturnable<Integer> cir){
        var cable=(BaseWireEntity)(Object)this;
        if(cable.level().isClientSide&&IndustrialCableRuntime.profile(cable)!=null&&IndustrialCableRuntime.failed(cable))
            cir.setReturnValue(-1);
    }
    @Inject(method="getResistance",at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$resistance(CallbackInfoReturnable<Float> cir){
        var cable=(BaseWireEntity)(Object)this;
        var profile=IndustrialCableRuntime.profile(cable);
        if(profile!=null&&cable.getWireEntry()!=null)
            cir.setReturnValue(IndustrialCableRuntime.resistance(cable,profile));
    }
    @Inject(method="isInsulated",at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$insulation(CallbackInfoReturnable<Boolean> cir){
        var cable=(BaseWireEntity)(Object)this;
        if(IndustrialCableRuntime.profile(cable)!=null&&IndustrialCableRuntime.failed(cable))
            cir.setReturnValue(false);
    }
}
