package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.wire.HangingWireRenderer;

@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class IedCableClientRegistration {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        // Preserve the entity fallback until the IED chunk-mesh packet arrives.
        event.registerEntityRenderer(IedCableEntities.HANGING.get(),HangingWireRenderer::new);
    }
}
