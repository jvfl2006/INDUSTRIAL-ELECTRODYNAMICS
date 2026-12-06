package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class IedCableClientRegistration {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        // Preserve the entity fallback until the IED chunk-mesh packet arrives.
        if(net.minecraftforge.fml.ModList.get().isLoaded("powergrid"))LegacyCableClientRegistration.register(event);
        event.registerEntityRenderer(IedCableEntities.NATIVE_HANGING.get(),io.github.jvfl2006.industrialelectrodynamics.visual.NativeHangingCableRenderer::new);
    }
}
