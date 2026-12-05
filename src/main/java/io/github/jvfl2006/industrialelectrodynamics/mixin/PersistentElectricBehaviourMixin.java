package io.github.jvfl2006.industrialelectrodynamics.mixin;
import io.github.jvfl2006.industrialelectrodynamics.PersistentGridRuntime;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.IedElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ElectricBehaviour.class,remap=false)
public abstract class PersistentElectricBehaviourMixin {
    @Shadow @Final private IElectricEntity element;
    @Unique private boolean ied$destroying;
    @Inject(method="initialize",at=@At("HEAD"),remap=false)
    private void ied$initialize(CallbackInfo ci){if(element instanceof IedElectricBlockEntity e)PersistentGridRuntime.resume(e);}
    @Inject(method="unpause",at=@At("HEAD"),remap=false)
    private void ied$resume(CallbackInfo ci){if(!ied$destroying&&element instanceof IedElectricBlockEntity e)PersistentGridRuntime.resume(e);}
    @Inject(method="pause",at=@At("RETURN"),remap=false)
    private void ied$pause(CallbackInfo ci){if(!ied$destroying&&element instanceof IedElectricBlockEntity e)PersistentGridRuntime.pause(e);}
    @Inject(method="remove",at=@At("HEAD"),remap=false)
    private void ied$remove(CallbackInfo ci){ied$destroying=true;if(element instanceof IedElectricBlockEntity e)PersistentGridRuntime.removed(e);}
}
