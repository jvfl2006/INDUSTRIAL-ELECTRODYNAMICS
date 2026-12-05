package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.EmbeddedLiveMna;
import org.patryk3211.powergrid.config.CSolver;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.solver.IMNA;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=CSolver.SolverBackend.class,remap=false)
public abstract class EmbeddedJavaBackendMixin {
    @Inject(method="create",at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$selectEmbeddedJava(ElectricalNetwork network,CallbackInfoReturnable<IMNA> cir){
        if(EmbeddedLiveMna.ENABLED&&(Object)this==CSolver.SolverBackend.JAVA)
            cir.setReturnValue(new EmbeddedLiveMna(network));
    }
}
