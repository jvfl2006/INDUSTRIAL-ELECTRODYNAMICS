package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialCableRuntime;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** IED cable physics through the existing entity lifecycle and contact adapter. */
@Mixin(value=BaseWireEntity.class,remap=false)
public abstract class IndustrialCableMixin {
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
