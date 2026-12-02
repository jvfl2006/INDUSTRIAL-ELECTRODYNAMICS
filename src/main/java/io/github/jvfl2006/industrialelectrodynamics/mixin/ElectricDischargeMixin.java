package io.github.jvfl2006.industrialelectrodynamics.mixin;
import io.github.jvfl2006.industrialelectrodynamics.WorldDischargeEngine;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=ElectricBlockEntity.class,remap=false)
public abstract class ElectricDischargeMixin {
 @Inject(method="tick",at=@At("TAIL"),remap=false)
 private void ied$observeConductors(CallbackInfo ci){WorldDischargeEngine.observe((ElectricBlockEntity)(Object)this);}
}
