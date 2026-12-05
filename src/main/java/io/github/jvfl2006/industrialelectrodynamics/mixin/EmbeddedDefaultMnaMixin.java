package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.EmbeddedLiveMna;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.solver.IMNA;
import org.patryk3211.powergrid.electricity.sim.solver.JavaMNA;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replace only the default Java instance before any node or precision setup.
 * Explicit factory constructors and NATIVE are untouched. */
@Mixin(value=ElectricalNetwork.class,remap=false)
public abstract class EmbeddedDefaultMnaMixin {
    @Shadow private IMNA mna;
    @Inject(method="<init>(Z)V",at=@At("RETURN"),remap=false)
    private void ied$useEmbeddedDefault(boolean addGMin,CallbackInfo ci){
        if(EmbeddedLiveMna.ENABLED&&mna instanceof JavaMNA){
            var next=new EmbeddedLiveMna((ElectricalNetwork)(Object)this);
            mna.cleanup();mna=next;
        }
    }
}
