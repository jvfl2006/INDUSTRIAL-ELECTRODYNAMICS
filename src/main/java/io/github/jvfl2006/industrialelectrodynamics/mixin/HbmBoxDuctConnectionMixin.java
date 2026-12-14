package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.IedHbmBoxDuctBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * HBM 0.3.0-beta.2 BoxDuctBlock#connects() only recognizes native HBM
 * IFluidConnectorMK2. Preserve all of its original native connections; add a
 * visually joined arm only when the neighbor is an eligible IED Forge port.
 *
 * Optional mixin: the config plugin skips this target when HBM is absent.
 */
@Mixin(targets="com.hbm_m.block.network.BoxDuctBlock",remap=false)
public abstract class HbmBoxDuctConnectionMixin {
    @Inject(method="connects",at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$connectLargeFluidDuct(BlockGetter level,BlockPos pos,Direction dir,
                                          CallbackInfoReturnable<Boolean> result) {
        if(IedHbmBoxDuctBridge.connects(level,pos,dir))
            result.setReturnValue(true);
    }
}
