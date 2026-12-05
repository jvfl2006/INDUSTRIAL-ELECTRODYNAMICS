package io.github.jvfl2006.industrialelectrodynamics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualClient;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.electricity.wire.HangingWireRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=HangingWireRenderer.class,remap=false)
public abstract class HangingWireVisualMixin {
    @Inject(method={"render(Lorg/patryk3211/powergrid/electricity/wire/HangingWireEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V","m_7392_(Lorg/patryk3211/powergrid/electricity/wire/HangingWireEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"},at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$avoidDuplicate(HangingWireEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffer,int light,CallbackInfo ci){
        // Do not suppress the fallback before a valid replacement is received.
        if(entity.level()==net.minecraft.client.Minecraft.getInstance().level&&CableVisualClient.managed(entity.getUUID()))ci.cancel();
    }
}
