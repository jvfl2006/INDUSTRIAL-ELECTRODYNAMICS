package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class IedCableClientRegistration {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerBlockEntityRenderer(GeneratorRegistry.ROTOR_ENTITY.get(),GeneratorRotorRenderer::new);
        event.registerEntityRenderer(IedCableEntities.NATIVE_HANGING.get(),io.github.jvfl2006.industrialelectrodynamics.visual.NativeHangingCableRenderer::new);
    }
}
