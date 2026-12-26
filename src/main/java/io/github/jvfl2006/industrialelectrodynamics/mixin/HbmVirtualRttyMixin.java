package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.ics.HbmNativePanelLink;
import io.github.jvfl2006.industrialelectrodynamics.ics.HbmVirtualChannelId;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reserved virtual frequencies only; ordinary native HBM transmissions are unchanged. */
@Pseudo
@Mixin(targets="com.hbm_m.blockentity.network.radio.RTTYNetwork",remap=false)
public abstract class HbmVirtualRttyMixin {
    @Inject(method="listen(Lnet/minecraft/world/level/Level;Ljava/lang/String;)Lcom/hbm_m/blockentity/network/radio/RTTYNetwork$RttyChannel;",
        at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private static void ied$virtualListen(Level level,String frequency,CallbackInfoReturnable<Object> cir){
        if(HbmVirtualChannelId.reserved(frequency))cir.setReturnValue(HbmNativePanelLink.radio(level,frequency));
    }

    @Inject(method="broadcast(Lnet/minecraft/world/level/Level;Ljava/lang/String;Ljava/lang/Object;)V",
        at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private static void ied$virtualBroadcast(Level level,String frequency,Object signal,CallbackInfo ci){
        if(HbmVirtualChannelId.reservedControl(frequency)){
            HbmNativePanelLink.controlBroadcast(level,frequency,signal);
            ci.cancel();
        }
    }
}
