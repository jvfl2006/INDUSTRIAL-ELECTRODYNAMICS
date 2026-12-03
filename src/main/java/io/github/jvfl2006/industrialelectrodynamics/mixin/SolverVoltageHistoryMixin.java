package io.github.jvfl2006.industrialelectrodynamics.mixin;
import io.github.jvfl2006.industrialelectrodynamics.SolverVoltageHistory;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=ElectricalNetwork.class,remap=false)
public abstract class SolverVoltageHistoryMixin {
 @Inject(method="prepare",at=@At("HEAD"),remap=false)
 private void ied$begin(int steps,CallbackInfo ci){SolverVoltageHistory.begin((ElectricalNetwork)(Object)this,steps);}
 @Inject(method="singleTick",at=@At("RETURN"),remap=false)
 private void ied$sample(CallbackInfo ci){SolverVoltageHistory.sample((ElectricalNetwork)(Object)this);io.github.jvfl2006.industrialelectrodynamics.DM300Runtime.sample((ElectricalNetwork)(Object)this);}
}
