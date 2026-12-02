package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialCableRuntime;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.spongepowered.asm.mixin.Mixin;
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
public abstract class IndustrialCableMixin {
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
    }
    @Inject(method={"readAdditionalSaveData","m_7378_"},at=@At("RETURN"),remap=false)
    private void ied$readInsulation(CompoundTag tag,CallbackInfo ci){
        var cable=(BaseWireEntity)(Object)this;
        if(IndustrialCableRuntime.profile(cable)!=null&&tag.getBoolean(IndustrialCableRuntime.FAILED))
            cable.getPersistentData().putBoolean(IndustrialCableRuntime.FAILED,true);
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
